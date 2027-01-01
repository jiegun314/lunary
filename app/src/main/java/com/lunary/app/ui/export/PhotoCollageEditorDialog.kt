package com.lunary.app.ui.export

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.lunary.app.R
import com.lunary.app.data.export.DailyJournalEvent
import com.lunary.app.data.export.ExportTheme
import com.lunary.app.data.export.PhotoPlacement
import kotlin.math.roundToInt

@Composable
internal fun PhotoCollageEditorDialog(
    eventsWithPhotos: List<DailyJournalEvent>,
    currentLayouts: Map<String, List<PhotoPlacement>>,
    theme: ExportTheme,
    onApply: (eventId: String, placements: List<PhotoPlacement>) -> Unit,
    onReset: (eventId: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (eventsWithPhotos.isEmpty()) {
        onDismiss()
        return
    }
    var selectedEventId by remember(eventsWithPhotos) {
        mutableStateOf(eventsWithPhotos.first().id)
    }
    val activeEvent = eventsWithPhotos.firstOrNull { it.id == selectedEventId }
        ?: eventsWithPhotos.first()

    var workingLayouts by remember(eventsWithPhotos, currentLayouts) {
        mutableStateOf(
            eventsWithPhotos.associate { event ->
                val initial = currentLayouts[event.id]
                    ?.takeIf { it.size == event.imageDataUris.size }
                    ?: defaultGridPlacements(event.imageDataUris.size)
                event.id to initial
            }
        )
    }
    var modifiedEventIds by remember(eventsWithPhotos, currentLayouts) {
        mutableStateOf(emptySet<String>())
    }
    val workingPlacements = workingLayouts[activeEvent.id]
        ?: defaultGridPlacements(activeEvent.imageDataUris.size)

    fun updateActivePlacements(updated: List<PhotoPlacement>) {
        workingLayouts = workingLayouts + (activeEvent.id to updated)
        modifiedEventIds = modifiedEventIds + activeEvent.id
    }

    var selectedIndex by remember(activeEvent.id) { mutableIntStateOf(0) }
    val safeSelectedIndex = selectedIndex.coerceIn(0, (workingPlacements.size - 1).coerceAtLeast(0))

    val boardBg = when (theme) {
        ExportTheme.STATIONERY -> Color(0xFFFAF6F0)
        ExportTheme.MINIMAL_WHITE -> Color(0xFFFFFFFF)
        ExportTheme.MOONLIGHT -> Color(0xFF1B1528)
    }
    val polaroidBg = when (theme) {
        ExportTheme.MOONLIGHT -> Color(0xFF2B233F)
        else -> Color(0xFFFFFFFF)
    }
    val boardBorder = when (theme) {
        ExportTheme.STATIONERY -> Color(0xFFE5DCCD)
        ExportTheme.MINIMAL_WHITE -> Color(0xFFE4E4E7)
        ExportTheme.MOONLIGHT -> Color(0xFF382E52)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.export_layout_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.export_layout_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (eventsWithPhotos.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(eventsWithPhotos, key = { it.id }) { event ->
                            FilterChip(
                                selected = event.id == activeEvent.id,
                                onClick = { selectedEventId = event.id },
                                label = {
                                    Text(
                                        text = event.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }

                val currentPlacements by rememberUpdatedState(workingPlacements)
                val currentSafeSelected by rememberUpdatedState(safeSelectedIndex)
                val currentUpdatePlacements by rememberUpdatedState(::updateActivePlacements)

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(boardBg)
                        .border(1.dp, boardBorder, RoundedCornerShape(12.dp))
                ) {
                    val boardWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val boardHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val itemWidthDp = with(LocalDensity.current) { (boardWidthPx * 0.44f).toDp() }
                    val itemWidthPx = boardWidthPx * 0.44f
                    val itemHeightPx = itemWidthPx * 0.75f

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activeEvent.id, boardWidthPx, boardHeightPx) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val latest = currentPlacements
                                    val hitIndex = findTopmostPhotoAt(
                                        position = down.position,
                                        placements = latest,
                                        boardWidthPx = boardWidthPx,
                                        boardHeightPx = boardHeightPx,
                                        itemWidthPx = itemWidthPx,
                                        itemHeightPx = itemHeightPx
                                    )
                                    val targetIndex = hitIndex ?: currentSafeSelected
                                    if (hitIndex != null) {
                                        selectedIndex = hitIndex
                                        val maxZ = latest.maxOfOrNull { it.zIndex } ?: 0
                                        if (latest[hitIndex].zIndex < maxZ) {
                                            currentUpdatePlacements(
                                                latest.mapIndexed { i, p ->
                                                    if (i == hitIndex) p.copy(zIndex = maxZ + 1) else p
                                                }
                                            )
                                        }
                                    }

                                    var pastTouchSlop = false
                                    val touchSlop = viewConfiguration.touchSlop
                                    var totalZoom = 1f
                                    var totalRotation = 0f
                                    var totalPan = Offset.Zero

                                    do {
                                        val event = awaitPointerEvent()
                                        val canceled = event.changes.any { it.isConsumed }
                                        if (!canceled) {
                                            val zoomChange = event.calculateZoom()
                                            val rotationChange = event.calculateRotation()
                                            val panChange = event.calculatePan()

                                            if (!pastTouchSlop) {
                                                totalZoom *= zoomChange
                                                totalRotation += rotationChange
                                                totalPan += panChange

                                                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                                val zoomMotion = kotlin.math.abs(1f - totalZoom) * centroidSize
                                                val rotationMotion = kotlin.math.abs(
                                                    totalRotation * Math.PI.toFloat() * centroidSize / 180f
                                                )
                                                val panMotion = totalPan.getDistance()

                                                if (zoomMotion > touchSlop ||
                                                    rotationMotion > touchSlop ||
                                                    panMotion > touchSlop
                                                ) {
                                                    pastTouchSlop = true
                                                }
                                            }

                                            if (pastTouchSlop) {
                                                if (rotationChange != 0f || zoomChange != 1f || panChange != Offset.Zero) {
                                                    val snapshot = currentPlacements
                                                    currentUpdatePlacements(
                                                        snapshot.mapIndexed { i, p ->
                                                            if (i != targetIndex) p
                                                            else p.copy(
                                                                xFraction = (p.xFraction + panChange.x / boardWidthPx)
                                                                    .coerceIn(0.08f, 0.92f),
                                                                yFraction = (p.yFraction + panChange.y / boardHeightPx)
                                                                    .coerceIn(0.08f, 0.92f),
                                                                scale = (p.scale * zoomChange).coerceIn(0.55f, 1.5f),
                                                                rotationDeg = normalizeAngle(p.rotationDeg + rotationChange)
                                                            )
                                                        }
                                                    )
                                                }
                                                event.changes.forEach { change ->
                                                    if (change.positionChanged()) change.consume()
                                                }
                                            }
                                        }
                                    } while (!canceled && event.changes.any { it.pressed })
                                }
                            }
                    ) {
                        activeEvent.imageDataUris.forEachIndexed { index, dataUri ->
                            val placement = workingPlacements.getOrNull(index) ?: return@forEachIndexed
                            val isSelected = index == safeSelectedIndex
                            val bitmap = remember(dataUri) { decodeDataUriBitmap(dataUri) }
                            val centerX = placement.xFraction * boardWidthPx
                            val centerY = placement.yFraction * boardHeightPx

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = polaroidBg,
                                shadowElevation = if (isSelected) 8.dp else 3.dp,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else boardBorder
                                ),
                                modifier = Modifier
                                    .width(itemWidthDp)
                                    .zIndex(placement.zIndex.toFloat())
                                    .offset {
                                        IntOffset(
                                            x = (centerX - itemWidthPx / 2f).roundToInt(),
                                            y = (centerY - itemHeightPx / 2f).roundToInt()
                                        )
                                    }
                                    .graphicsLayer {
                                        rotationZ = placement.rotationDeg
                                        scaleX = placement.scale
                                        scaleY = placement.scale
                                    }
                            ) {
                                Box(modifier = Modifier.padding(5.dp)) {
                                    bitmap?.let {
                                        Image(
                                            bitmap = it,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(4f / 3f)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                workingPlacements.getOrNull(safeSelectedIndex)?.let { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.export_layout_angle,
                                    current.rotationDeg.roundToInt()
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = {
                                        updateActivePlacements(
                                            workingPlacements.mapIndexed { i, p ->
                                                if (i == safeSelectedIndex) {
                                                    p.copy(rotationDeg = normalizeAngle(p.rotationDeg - 90f))
                                                } else p
                                            }
                                        )
                                    }
                                ) { Text("-90°") }
                                TextButton(
                                    onClick = {
                                        updateActivePlacements(
                                            workingPlacements.mapIndexed { i, p ->
                                                if (i == safeSelectedIndex) p.copy(rotationDeg = 0f) else p
                                            }
                                        )
                                    }
                                ) { Text("0°") }
                                TextButton(
                                    onClick = {
                                        updateActivePlacements(
                                            workingPlacements.mapIndexed { i, p ->
                                                if (i == safeSelectedIndex) {
                                                    p.copy(rotationDeg = normalizeAngle(p.rotationDeg + 90f))
                                                } else p
                                            }
                                        )
                                    }
                                ) { Text("+90°") }
                            }
                        }
                        Slider(
                            value = current.rotationDeg.coerceIn(-180f, 180f),
                            onValueChange = { angle ->
                                updateActivePlacements(
                                    workingPlacements.mapIndexed { i, p ->
                                        if (i == safeSelectedIndex) p.copy(rotationDeg = angle) else p
                                    }
                                )
                            },
                            valueRange = -180f..180f
                        )
                        Text(
                            text = stringResource(
                                R.string.export_layout_scale,
                                (current.scale * 100f).roundToInt()
                            ),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = current.scale,
                            onValueChange = { scale ->
                                updateActivePlacements(
                                    workingPlacements.mapIndexed { i, p ->
                                        if (i == safeSelectedIndex) p.copy(scale = scale) else p
                                    }
                                )
                            },
                            valueRange = 0.55f..1.5f
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            updateActivePlacements(scatterPlacements(activeEvent.imageDataUris.size))
                        }
                    ) {
                        Text(stringResource(R.string.export_layout_scatter))
                    }
                    OutlinedButton(
                        onClick = {
                            onReset(activeEvent.id)
                            workingLayouts = workingLayouts + (activeEvent.id to defaultGridPlacements(activeEvent.imageDataUris.size))
                            modifiedEventIds = modifiedEventIds - activeEvent.id
                        }
                    ) {
                        Text(stringResource(R.string.export_layout_reset_grid))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            modifiedEventIds.forEach { id ->
                                workingLayouts[id]?.let { placements -> onApply(id, placements) }
                            }
                            onDismiss()
                        }
                    ) {
                        Text(stringResource(R.string.export_layout_done))
                    }
                }
            }
        }
    }
}

private fun findTopmostPhotoAt(
    position: Offset,
    placements: List<PhotoPlacement>,
    boardWidthPx: Float,
    boardHeightPx: Float,
    itemWidthPx: Float,
    itemHeightPx: Float
): Int? {
    val sortedIndices = placements.indices.sortedByDescending { placements[it].zIndex }
    for (index in sortedIndices) {
        val p = placements[index]
        val cx = p.xFraction * boardWidthPx
        val cy = p.yFraction * boardHeightPx
        val dx = position.x - cx
        val dy = position.y - cy
        val rad = Math.toRadians(-p.rotationDeg.toDouble())
        val cos = kotlin.math.cos(rad).toFloat()
        val sin = kotlin.math.sin(rad).toFloat()
        val localX = (dx * cos - dy * sin) / p.scale
        val localY = (dx * sin + dy * cos) / p.scale
        if (kotlin.math.abs(localX) <= itemWidthPx / 2f &&
            kotlin.math.abs(localY) <= itemHeightPx / 2f
        ) {
            return index
        }
    }
    return null
}

private fun decodeDataUriBitmap(dataUri: String): ImageBitmap? {
    val base64 = dataUri.substringAfter("base64,", "")
    if (base64.isEmpty()) return null
    return runCatching {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

private fun normalizeAngle(angle: Float): Float {
    var a = angle % 360f
    if (a > 180f) a -= 360f
    if (a < -180f) a += 360f
    return a
}

private fun defaultGridPlacements(count: Int): List<PhotoPlacement> {
    if (count <= 0) return emptyList()
    if (count == 1) return listOf(PhotoPlacement(0.5f, 0.5f, 0f, 1.25f, 1))
    val cols = 2
    val rows = (count + cols - 1) / cols
    return List(count) { i ->
        val c = i % cols
        val r = i / cols
        val x = (c + 0.5f) / cols
        val y = (r + 0.5f) / rows
        PhotoPlacement(xFraction = x, yFraction = y, rotationDeg = 0f, scale = 0.92f, zIndex = i)
    }
}

private fun scatterPlacements(count: Int): List<PhotoPlacement> {
    val presets = listOf(
        PhotoPlacement(0.30f, 0.38f, -7f, 0.96f, 1),
        PhotoPlacement(0.70f, 0.35f, 6f, 0.96f, 2),
        PhotoPlacement(0.34f, 0.68f, 5f, 0.94f, 3),
        PhotoPlacement(0.68f, 0.66f, -6f, 0.94f, 4)
    )
    return List(count) { i ->
        if (i < presets.size) presets[i]
        else {
            val angle = if (i % 2 == 0) -5f else 5f
            PhotoPlacement(
                xFraction = 0.25f + ((i * 19) % 50) / 100f,
                yFraction = 0.25f + ((i * 23) % 50) / 100f,
                rotationDeg = angle,
                scale = 0.88f,
                zIndex = i + 1
            )
        }
    }
}
