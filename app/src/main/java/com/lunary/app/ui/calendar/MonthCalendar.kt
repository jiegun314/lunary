package com.lunary.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lunary.app.ui.LunarDate
import androidx.compose.ui.unit.sp
import com.lunary.app.ui.weekdayShort
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

fun monthGridDates(month: YearMonth, firstDayOfWeek: DayOfWeek): List<LocalDate> {
    val first = month.atDay(1)
    val offset = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val start = first.minusDays(offset.toLong())
    return List(42) { start.plusDays(it.toLong()) }
}

@Composable
fun WeekdayHeader(firstDayOfWeek: DayOfWeek, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth()) {
        for (i in 0 until 7) {
            val day = DayOfWeek.of(((firstDayOfWeek.value - 1 + i) % 7) + 1)
            Text(
                text = weekdayShort(day),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    eventColorsByDate: Map<LocalDate, List<Int>>,
    firstDayOfWeek: DayOfWeek,
    cellSize: Dp,
    onDateClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    letterDates: Set<LocalDate> = emptySet(),
    showLunarCalendar: Boolean = true,
    showChineseHolidays: Boolean = true,
    showWesternHolidays: Boolean = true
) {
    val dates = monthGridDates(month, firstDayOfWeek)
    val lunarLabels = androidx.compose.runtime.remember(dates, showLunarCalendar) {
        if (showLunarCalendar) {
            dates.associateWith { LunarDate.short(it) }
        } else {
            emptyMap()
        }
    }
    val holidayLabels = androidx.compose.runtime.remember(dates, showChineseHolidays, showWesternHolidays) {
        dates.associateWith { date ->
            com.lunary.app.domain.date.HolidayCalculator.getHolidays(date, showChineseHolidays, showWesternHolidays)
                .firstOrNull()?.name()
        }
    }
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val rowHeight = cellSize * fontScale
    Column(modifier = modifier.fillMaxWidth()) {
        dates.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth().height(rowHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                week.forEach { date ->
                    DayCell(
                        date = date,
                        inMonth = date.month == month.month,
                        selected = date == selectedDate,
                        today = date == today,
                        eventColors = eventColorsByDate[date].orEmpty(),
                        hasLetter = date in letterDates,
                        lunarText = lunarLabels[date].orEmpty(),
                        holidayText = holidayLabels[date],
                        cellSize = rowHeight,
                        onClick = { onDateClick(date) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    selected: Boolean,
    today: Boolean,
    eventColors: List<Int>,
    hasLetter: Boolean,
    lunarText: String,
    holidayText: String? = null,
    cellSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val textScale = fontScale.coerceAtMost(1.3f)
    val cellWidth = cellSize / fontScale
    val touchHeight = maxOf(48.dp, cellSize)

    val description = androidx.compose.ui.res.stringResource(
        when {
            hasLetter && eventColors.isNotEmpty() ->
                com.lunary.app.R.string.day_cell_description_event_letter
            hasLetter -> com.lunary.app.R.string.day_cell_description_letter
            else -> com.lunary.app.R.string.day_cell_description
        },
        date.year,
        date.monthValue,
        date.dayOfMonth,
        eventColors.size
    )

    val contentColor = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        inMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }

    val pillWidth = (cellWidth - 4.dp).coerceAtLeast(32.dp)
    val pillHeight = (cellSize - 4.dp).coerceAtLeast(36.dp)

    Box(
        modifier = modifier
            .requiredHeight(touchHeight)
            .semantics {
                contentDescription = description
                this.selected = selected
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // 1. 绝对水平垂直居中的选中背景指示块
        Box(
            modifier = Modifier
                .size(width = pillWidth, height = pillHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        selected -> MaterialTheme.colorScheme.primary
                        today -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else -> Color.Transparent
                    }
                )
        )

        // 2. 绝对水平垂直居中的日期与节日文本容器
        Column(
            modifier = Modifier
                .width(cellWidth - 8.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                color = contentColor,
                fontSize = (15f * textScale / fontScale).sp,
                lineHeight = (16f * textScale / fontScale).sp,
                fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Normal
            )

            val hasHoliday = !holidayText.isNullOrEmpty()
            val subText = holidayText ?: lunarText
            val subTextColor = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                hasHoliday -> MaterialTheme.colorScheme.primary
                else -> contentColor.copy(alpha = 0.78f)
            }

            if (subText.isNotEmpty()) {
                Text(
                    text = subText,
                    color = subTextColor,
                    fontSize = ((if (cellWidth < 44.dp) 7.5f else 8.5f) * textScale / fontScale).sp,
                    lineHeight = ((if (cellWidth < 44.dp) 9f else 10f) * textScale / fontScale).sp,
                    fontWeight = if (hasHoliday) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 3. 左侧悬浮书信线
        if (hasLetter) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp)
            ) {
                LetterDateLine(selected = selected, muted = !inMonth)
            }
        }

        // 4. 右侧悬浮事项点点
        if (eventColors.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
            ) {
                EventDots(colors = eventColors, maxDots = 5)
            }
        }
    }
}
