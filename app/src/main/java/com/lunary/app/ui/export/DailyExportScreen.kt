package com.lunary.app.ui.export

import android.content.Intent
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lunary.app.R
import com.lunary.app.data.export.ExportTheme
import com.lunary.app.ui.formatSelectedDate
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyExportScreen(
    onBack: () -> Unit,
    viewModel: DailyExportViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedHtml by remember { mutableStateOf<String?>(null) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }
    var showPhotoLayoutEditor by remember { mutableStateOf(false) }

    fun handleSaveUri(targetUri: android.net.Uri?) {
        val source = pendingSaveFile
        pendingSaveFile = null
        if (targetUri == null || source == null) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(targetUri)?.use { out ->
                        source.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            Toast.makeText(
                context,
                context.getString(if (ok) R.string.export_saved else R.string.export_failed),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = ::handleSaveUri
    )

    val saveHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html"),
        onResult = ::handleSaveUri
    )

    val hasSelection = state.options.includeEvents || state.options.includeLetters

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.export_preview_title))
                        Text(
                            text = formatSelectedDate(state.date),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = state.options.includeEvents,
                            onClick = viewModel::toggleEvents,
                            label = { Text(stringResource(R.string.export_include_events)) },
                            leadingIcon = if (state.options.includeEvents) {
                                { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                            } else null
                        )
                        FilterChip(
                            selected = state.options.includeLetters,
                            onClick = viewModel::toggleLetters,
                            label = { Text(stringResource(R.string.export_include_letters)) },
                            leadingIcon = if (state.options.includeLetters) {
                                { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                            } else null
                        )
                        FilterChip(
                            selected = state.options.includeImages,
                            onClick = viewModel::toggleImages,
                            enabled = state.options.includeEvents,
                            label = { Text(stringResource(R.string.export_include_images)) },
                            leadingIcon = if (state.options.includeImages && state.options.includeEvents) {
                                { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                            } else null
                        )
                        if (state.eventsHaveMapLocations) {
                            FilterChip(
                                selected = state.options.includeMap,
                                onClick = viewModel::toggleMap,
                                enabled = state.options.includeEvents,
                                label = { Text(stringResource(R.string.export_include_map)) },
                                leadingIcon = if (state.options.includeMap && state.options.includeEvents) {
                                    { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                        if (state.options.includeEvents && state.options.includeImages && state.eventsWithPhotos.isNotEmpty()) {
                            FilterChip(
                                selected = state.options.photoLayouts.isNotEmpty(),
                                onClick = { showPhotoLayoutEditor = true },
                                label = { Text(stringResource(R.string.export_photo_layout)) },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                                }
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ExportTheme.entries.forEachIndexed { index, theme ->
                            val labelRes = when (theme) {
                                ExportTheme.STATIONERY -> R.string.export_theme_stationery
                                ExportTheme.MINIMAL_WHITE -> R.string.export_theme_minimal
                                ExportTheme.MOONLIGHT -> R.string.export_theme_moonlight
                            }
                            SegmentedButton(
                                selected = state.options.theme == theme,
                                onClick = { viewModel.setTheme(theme) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ExportTheme.entries.size
                                ),
                                icon = {},
                                label = {
                                    Text(
                                        text = stringResource(labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SingleChoiceSegmentedButtonRow {
                            ExportFormat.entries.forEachIndexed { index, fmt ->
                                SegmentedButton(
                                    selected = state.format == fmt,
                                    onClick = { viewModel.setFormat(fmt) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ExportFormat.entries.size
                                    ),
                                    label = {
                                        Text(
                                            stringResource(
                                                if (fmt == ExportFormat.PDF) R.string.export_format_pdf
                                                else R.string.export_format_html
                                            )
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        OutlinedIconButton(
                            onClick = {
                                viewModel.generateExportFile(
                                    webView = webViewRef,
                                    onSuccess = { file, _, format ->
                                        pendingSaveFile = file
                                        val suggestedName = "Lunary-${state.date}.${format.extension}"
                                        when (format) {
                                            ExportFormat.PDF -> savePdfLauncher.launch(suggestedName)
                                            ExportFormat.HTML -> saveHtmlLauncher.launch(suggestedName)
                                        }
                                    },
                                    onError = {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.export_failed),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            },
                            enabled = hasSelection && !state.exporting && state.previewHtml != null,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_download),
                                contentDescription = stringResource(R.string.export_save_local),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                viewModel.generateExportFile(
                                    webView = webViewRef,
                                    onSuccess = { _, uri, format ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = format.mimeType
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(
                                                Intent.EXTRA_SUBJECT,
                                                "Lunary ${state.date}"
                                            )
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(
                                                shareIntent,
                                                context.getString(R.string.export_daily_journal)
                                            )
                                        )
                                    },
                                    onError = {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.export_failed),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            },
                            enabled = hasSelection && !state.exporting && state.previewHtml != null,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_share),
                                contentDescription = stringResource(R.string.export_share),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (state.appLockEnabled) {
                        Text(
                            text = stringResource(R.string.export_privacy_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            val html = state.previewHtml
            when {
                !hasSelection -> Text(
                    text = stringResource(R.string.export_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                html == null -> CircularProgressIndicator()
                else -> {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = false
                                settings.allowFileAccess = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                webViewRef = this
                            }
                        },
                        update = { webView ->
                            webViewRef = webView
                            if (lastLoadedHtml != html) {
                                lastLoadedHtml = html
                                webView.loadDataWithBaseURL(
                                    "file:///android_res/",
                                    html,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (state.exporting) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 6.dp
                ) {
                    Box(Modifier.padding(20.dp)) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }

    if (showPhotoLayoutEditor) {
        PhotoCollageEditorDialog(
            eventsWithPhotos = state.eventsWithPhotos,
            currentLayouts = state.options.photoLayouts,
            theme = state.options.theme,
            onApply = viewModel::setPhotoLayout,
            onReset = viewModel::resetPhotoLayout,
            onDismiss = { showPhotoLayoutEditor = false }
        )
    }
}
