package com.lunary.app.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import android.view.View
import android.webkit.WebView
import androidx.core.content.FileProvider
import com.lunary.app.R
import com.lunary.app.data.attachment.AttachmentStore
import com.lunary.app.domain.date.HolidayCalculator
import com.lunary.app.domain.date.eventDayMetric
import com.lunary.app.domain.model.Category
import com.lunary.app.domain.model.Event
import com.lunary.app.domain.model.LeapDayPolicy
import com.lunary.app.domain.model.Letter
import com.lunary.app.domain.repository.AttachmentRepository
import com.lunary.app.ui.LunarDate
import com.lunary.app.ui.calendar.DEFAULT_LETTER_DOT_COLOR_ARGB
import com.lunary.app.ui.detail.decodeOrientedBoundedImage
import com.lunary.app.ui.formatTime
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Singleton
class DailyJournalExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val attachmentRepository: AttachmentRepository,
    private val attachmentStore: AttachmentStore
) {
    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    suspend fun buildDocument(
        date: LocalDate,
        today: LocalDate,
        events: List<Event>,
        letters: List<Letter>,
        categories: List<Category>,
        leapDayPolicy: LeapDayPolicy,
        showLunarCalendar: Boolean,
        showChineseHolidays: Boolean,
        showWesternHolidays: Boolean,
        letterSenderDotColors: Map<String, Int>,
        includeImages: Boolean
    ): DailyJournalDocument = withContext(Dispatchers.IO) {
        val lunarText = if (showLunarCalendar) LunarDate.full(date) else null
        val holidayNames = HolidayCalculator.getHolidays(date, showChineseHolidays, showWesternHolidays)
            .map { it.name() }
        val holidayText = holidayNames.takeIf { it.isNotEmpty() }?.joinToString(" · ")

        val categoryById = categories.associateBy { it.id }
        val journalEvents = events.map { event ->
            val attachments = attachmentRepository.observeForEvent(event.id).first()
            val images = if (includeImages) {
                attachments
                    .filter { it.mimeType.startsWith("image/") }
                    .mapNotNull { attachment ->
                        attachmentStore.fileFor(attachment)?.let(::encodeImageAsDataUri)
                    }
            } else {
                emptyList()
            }
            val others = attachments
                .filterNot { it.mimeType.startsWith("image/") }
                .map { it.displayName }
            DailyJournalEvent(
                id = event.id,
                title = event.title,
                emoji = event.emoji,
                categoryName = categoryById[event.categoryId]?.name,
                metricLabel = formatMetricLabel(event, leapDayPolicy, today),
                colorArgb = event.colorArgb,
                locations = event.locations.map {
                    DailyJournalLocation(
                        label = it.label,
                        latitude = it.latitude,
                        longitude = it.longitude
                    )
                },
                notes = event.note,
                imageDataUris = images,
                otherAttachmentNames = others
            )
        }

        val journalLetters = letters.map { letter ->
            DailyJournalLetter(
                timeText = formatTime(letter.timeMinutes),
                sender = letter.sender,
                recipient = letter.recipient,
                subject = letter.subject,
                content = letter.content,
                dotColorArgb = letterSenderDotColors[letter.sender.trim()]
                    ?: DEFAULT_LETTER_DOT_COLOR_ARGB
            )
        }

        DailyJournalDocument(
            date = date,
            lunarText = lunarText,
            holidayText = holidayText,
            events = journalEvents,
            letters = journalLetters
        )
    }

    suspend fun writeHtmlFile(html: String, date: LocalDate): File = withContext(Dispatchers.IO) {
        val target = File(exportsDir, "Lunary-$date.html")
        target.writeText(html, Charsets.UTF_8)
        target
    }

    /**
     * Renders the already-loaded [webView] content into a multi-page A4 PDF file.
     * Must be called on the main thread after [WebView] finishes loading.
     */
    fun renderPdfFromWebView(webView: WebView, date: LocalDate): File {
        val target = File(exportsDir, "Lunary-$date.pdf")
        val renderWidthPx = 794 // A4 width at 96 dpi
        val pageWidthPt = 595 // A4 width at 72 dpi
        val pageHeightPt = 842 // A4 height at 72 dpi
        val scale = pageWidthPt.toFloat() / renderWidthPx.toFloat()
        val pageHeightInWebPx = (pageHeightPt / scale).toInt()

        val widthSpec = View.MeasureSpec.makeMeasureSpec(renderWidthPx, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        webView.measure(widthSpec, heightSpec)
        val totalHeight = webView.measuredHeight.coerceAtLeast(pageHeightInWebPx)
        webView.layout(0, 0, renderWidthPx, totalHeight)

        val pdfDocument = PdfDocument()
        try {
            var offsetY = 0
            var pageNumber = 1
            while (offsetY < totalHeight) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas: Canvas = page.canvas
                canvas.scale(scale, scale)
                canvas.translate(0f, -offsetY.toFloat())
                webView.draw(canvas)
                pdfDocument.finishPage(page)
                offsetY += pageHeightInWebPx
                pageNumber++
            }
            target.outputStream().use { out ->
                pdfDocument.writeTo(out)
            }
        } finally {
            pdfDocument.close()
        }
        return target
    }

    fun contentUriFor(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun formatMetricLabel(event: Event, policy: LeapDayPolicy, today: LocalDate): String {
        val metric = eventDayMetric(event, policy, today)
        if (metric.isToday) {
            return metric.anniversaryYears?.let {
                context.getString(R.string.anniversary_years, it)
            } ?: context.getString(R.string.interval_today)
        }
        val prefix = context.getString(
            if (metric.isPast) R.string.metric_past else R.string.metric_future
        )
        val unit = context.getString(R.string.metric_day_unit)
        return "$prefix ${metric.days} $unit"
    }

    private fun encodeImageAsDataUri(file: File): String? {
        val bitmap = decodeOrientedBoundedImage(file, maxDimension = 1200) ?: return null
        return try {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            val base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$base64"
        } finally {
            bitmap.recycle()
        }
    }
}
