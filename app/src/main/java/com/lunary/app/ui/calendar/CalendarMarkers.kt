package com.lunary.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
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
import com.lunary.app.ui.components.LetterAccent

/**
 * 日期两侧的标记：左侧为书信细竖线，右侧为事项圆点。
 * 两侧占位固定且紧贴日期数字，保证中间日期文字始终水平居中，
 * 且在选中与未选中状态下均清晰可见。
 */
@Composable
internal fun DateMarkers(
    selected: Boolean,
    muted: Boolean,
    hasLetter: Boolean,
    eventColors: List<Int>,
    modifier: Modifier = Modifier,
    maxDots: Int = 4,
    sideSlotWidth: Dp = 7.dp,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(sideSlotWidth)
                .padding(end = 2.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (hasLetter) {
                LetterDateLine(selected = selected, muted = muted)
            }
        }
        content()
        Box(
            modifier = Modifier
                .width(sideSlotWidth)
                .padding(start = 2.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (eventColors.isNotEmpty()) {
                EventDots(
                    colors = eventColors,
                    maxDots = maxDots,
                    selected = selected,
                    muted = muted
                )
            }
        }
    }
}

@Composable
internal fun LetterDateLine(selected: Boolean, muted: Boolean) {
    Box(
        modifier = Modifier
            .width(2.dp)
            .height(12.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.onPrimary
                    muted -> LetterAccent.copy(alpha = 0.45f)
                    else -> LetterAccent
                }
            )
    )
}

@Composable
internal fun EventDots(
    colors: List<Int>,
    maxDots: Int,
    selected: Boolean = false,
    muted: Boolean = false
) {
    val visibleColors = colors.take(maxDots)
    val dotSize = when {
        visibleColors.size >= 4 -> 3.dp
        visibleColors.size == 3 -> 3.5.dp
        else -> 4.dp
    }
    val spacing = if (visibleColors.size >= 3) 1.dp else 1.5.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        visibleColors.forEach { argb ->
            val baseColor = if (argb != 0) Color(argb) else MaterialTheme.colorScheme.primary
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
