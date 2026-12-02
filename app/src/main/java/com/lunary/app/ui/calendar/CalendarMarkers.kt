package com.lunary.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal const val DEFAULT_LETTER_DOT_COLOR_ARGB = 0xFF7E57C2.toInt()
private val DefaultLetterDotColor = Color(DEFAULT_LETTER_DOT_COLOR_ARGB)

/**
 * 日期两侧的标记：
 * - 左侧为事项竖线（采用事项分类/自定义颜色；多事项时在 14.dp 高度内纵向分段染色）
 * - 右侧为书信圆点（支持按发件人自定义颜色，未配置时采用默认紫色，多封书信纵向居中排布，与日期数字垂直居中对齐）
 * 两侧占位固定且紧贴日期数字，保证中间日期文字始终水平居中，且在选中与未选中状态下均清晰可见。
 */
@Composable
internal fun DateMarkers(
    selected: Boolean,
    muted: Boolean,
    eventColors: List<Int>,
    modifier: Modifier = Modifier,
    letterCount: Int = 0,
    hasLetter: Boolean = letterCount > 0,
    letterDotColors: List<Int> = emptyList(),
    maxSegments: Int = 3,
    maxDots: Int = 4,
    sideSlotWidth: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    val effectiveLetterCount = if (letterCount > 0) letterCount else if (hasLetter) 1 else 0
    val resolvedDotColors = when {
        letterDotColors.isNotEmpty() -> letterDotColors
        effectiveLetterCount > 0 -> List(effectiveLetterCount) { DEFAULT_LETTER_DOT_COLOR_ARGB }
        else -> emptyList()
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(sideSlotWidth)
                .padding(end = 2.5.dp)
                .offset(y = 1.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (eventColors.isNotEmpty()) {
                EventDateLines(
                    colors = eventColors,
                    maxSegments = maxSegments,
                    selected = selected,
                    muted = muted
                )
            }
        }
        content()
        Box(
            modifier = Modifier
                .width(sideSlotWidth)
                .padding(start = 2.5.dp)
                .offset(y = 1.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (resolvedDotColors.isNotEmpty()) {
                LetterDots(
                    colors = resolvedDotColors,
                    maxDots = maxDots,
                    selected = selected,
                    muted = muted
                )
            }
        }
    }
}

@Composable
internal fun EventDateLines(
    colors: List<Int>,
    maxSegments: Int = 3,
    selected: Boolean = false,
    muted: Boolean = false
) {
    val visibleColors = colors.take(maxSegments)
    val segmentHeight = when (visibleColors.size) {
        1 -> 14.dp
        2 -> 6.5.dp
        else -> 4.dp
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        visibleColors.forEach { argb ->
            val baseColor = if (argb != 0) Color(argb) else MaterialTheme.colorScheme.primary
            val lineColor = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                muted -> baseColor.copy(alpha = 0.45f)
                else -> baseColor
            }
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(segmentHeight)
                    .clip(RoundedCornerShape(1.25.dp))
                    .background(lineColor)
            )
        }
    }
}

@Composable
internal fun LetterDots(
    colors: List<Int>,
    maxDots: Int = 4,
    selected: Boolean = false,
    muted: Boolean = false
) {
    val visibleColors = colors.take(maxDots)
    if (visibleColors.isEmpty()) return
    val visibleCount = visibleColors.size
    val dotSize = when {
        visibleCount >= 4 -> 3.25.dp
        visibleCount == 3 -> 4.dp
        else -> 4.5.dp
    }
    val spacing = if (visibleCount >= 3) 1.dp else 1.5.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        visibleColors.forEach { argb ->
            val baseColor = if (argb != 0) Color(argb) else DefaultLetterDotColor
            val dotColor = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                muted -> baseColor.copy(alpha = 0.45f)
                else -> baseColor
            }
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}
