package com.lunary.app.ui.export

import android.net.Uri
import android.webkit.WebView
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lunary.app.data.export.DailyExportOptions
import com.lunary.app.data.export.DailyJournalDocument
import com.lunary.app.data.export.DailyJournalEvent
import com.lunary.app.data.export.DailyJournalExporter
import com.lunary.app.data.export.DailyJournalHtmlBuilder
import com.lunary.app.data.export.ExportTheme
import com.lunary.app.data.export.PhotoPlacement
import com.lunary.app.data.lock.AppLockManager
import com.lunary.app.data.settings.SettingsRepository
import com.lunary.app.domain.date.DayMath
import com.lunary.app.domain.repository.CategoryRepository
import com.lunary.app.domain.repository.EventRepository
import com.lunary.app.domain.repository.LetterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportFormat(val mimeType: String, val extension: String) {
    PDF("application/pdf", "pdf"),
    HTML("text/html", "html")
}

data class DailyExportUiState(
    val date: LocalDate,
    val options: DailyExportOptions = DailyExportOptions(),
    val format: ExportFormat = ExportFormat.PDF,
    val previewHtml: String? = null,
    val eventsWithPhotos: List<DailyJournalEvent> = emptyList(),
    val eventsHaveMapLocations: Boolean = false,
    val exporting: Boolean = false,
    val appLockEnabled: Boolean = false
)

@HiltViewModel
class DailyExportViewModel @Inject constructor(
    eventRepository: EventRepository,
    categoryRepository: CategoryRepository,
    letterRepository: LetterRepository,
    settingsRepository: SettingsRepository,
    appLockManager: AppLockManager,
    private val exporter: DailyJournalExporter,
    private val clock: Clock,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val epochDay: Long = savedStateHandle.get<Long>("epochDay")
        ?: LocalDate.now(clock).toEpochDay()
    val date: LocalDate = LocalDate.ofEpochDay(epochDay)

    private val _options = MutableStateFlow(DailyExportOptions())
    private val _format = MutableStateFlow(ExportFormat.PDF)
    private val _exporting = MutableStateFlow(false)
    private val _latestDocument = MutableStateFlow<DailyJournalDocument?>(null)

    private val documentFlow = combine(
        eventRepository.observeEvents(),
        categoryRepository.observeCategories(),
        letterRepository.observeLetters(),
        settingsRepository.settings,
        _options.map { it.includeImages }.distinctUntilChanged()
    ) { events, categories, letters, settings, includeImages ->
        val dayEvents = events
            .filter { DayMath.occursOn(it, date, settings.leapDayPolicy) }
            .sortedWith(compareBy({ it.dateMode }, { it.title }))
        val dayLetters = letters
            .filter { it.date == date }
            .sortedBy { it.timeMinutes }
        exporter.buildDocument(
            date = date,
            today = LocalDate.now(clock),
            events = dayEvents,
            letters = dayLetters,
            categories = categories,
            leapDayPolicy = settings.leapDayPolicy,
            showLunarCalendar = settings.showLunarCalendar,
            showChineseHolidays = settings.showChineseHolidays,
            showWesternHolidays = settings.showWesternHolidays,
            letterSenderDotColors = settings.letterSenderDotColors,
            includeImages = includeImages
        ).also { _latestDocument.value = it }
    }

    val uiState: StateFlow<DailyExportUiState> = combine(
        _options,
        _format,
        documentFlow,
        _exporting,
        appLockManager.state
    ) { options, format, doc, exporting, lockState ->
        DailyExportUiState(
            date = date,
            options = options,
            format = format,
            previewHtml = DailyJournalHtmlBuilder.build(doc, options, forWebView = true),
            eventsWithPhotos = doc.events.filter { it.imageDataUris.isNotEmpty() },
            eventsHaveMapLocations = doc.events.any { event ->
                event.locations.any { it.latitude != null && it.longitude != null }
            },
            exporting = exporting,
            appLockEnabled = lockState.enabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DailyExportUiState(date = date)
    )

    fun toggleEvents() {
        _options.value = _options.value.copy(includeEvents = !_options.value.includeEvents)
    }

    fun toggleLetters() {
        _options.value = _options.value.copy(includeLetters = !_options.value.includeLetters)
    }

    fun toggleImages() {
        _options.value = _options.value.copy(includeImages = !_options.value.includeImages)
    }

    fun toggleMap() {
        _options.value = _options.value.copy(includeMap = !_options.value.includeMap)
    }

    fun setTheme(theme: ExportTheme) {
        _options.value = _options.value.copy(theme = theme)
    }

    fun setPhotoLayout(eventId: String, placements: List<PhotoPlacement>) {
        _options.value = _options.value.copy(
            photoLayouts = _options.value.photoLayouts + (eventId to placements)
        )
    }

    fun resetPhotoLayout(eventId: String) {
        _options.value = _options.value.copy(
            photoLayouts = _options.value.photoLayouts - eventId
        )
    }

    fun setFormat(format: ExportFormat) {
        _format.value = format
    }

    fun generateExportFile(
        webView: WebView?,
        onSuccess: (File, Uri, ExportFormat) -> Unit,
        onError: () -> Unit
    ) {
        if (_exporting.value) return
        val format = _format.value
        val doc = _latestDocument.value
        val options = _options.value
        if (doc == null || (!options.includeEvents && !options.includeLetters)) {
            onError()
            return
        }
        _exporting.value = true
        viewModelScope.launch {
            try {
                val file = when (format) {
                    ExportFormat.PDF -> {
                        val wv = webView ?: error("WebView not ready")
                        withContext(Dispatchers.Main) {
                            exporter.renderPdfFromWebView(wv, date)
                        }
                    }
                    ExportFormat.HTML -> {
                        val standaloneHtml = withContext(Dispatchers.Default) {
                            DailyJournalHtmlBuilder.build(doc, options, forWebView = false)
                        }
                        exporter.writeHtmlFile(standaloneHtml, date)
                    }
                }
                val uri = exporter.contentUriFor(file)
                onSuccess(file, uri, format)
            } catch (_: Exception) {
                onError()
            } finally {
                _exporting.value = false
            }
        }
    }
}
