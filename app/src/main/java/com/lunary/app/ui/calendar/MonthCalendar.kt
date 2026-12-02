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
import com.lunary.app.ui.theme.LunaryTextStyles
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
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val textScale = fontScale.coerceAtMost(1.3f)
    Row(modifier = modifier.fillMaxWidth()) {
        for (i in 0 until 7) {
            val day = DayOfWeek.of(((firstDayOfWeek.value - 1 + i) % 7) + 1)
            Text(
                text = weekdayShort(day),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                fontSize = (12.5f * textScale / fontScale).sp,
                lineHeight = (16f * textScale / fontScale).sp,
                fontWeight = FontWeight.Medium,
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
    letterCountsByDate: Map<LocalDate, Int> = emptyMap(),
    letterDotColorsByDate: Map<LocalDate, List<Int>> = emptyMap(),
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
                    val letterCount = letterCountsByDate[date]
                        ?: if (date in letterDates) 1 else 0
                    DayCell(
                        date = date,
                        inMonth = date.month == month.month,
                        selected = date == selectedDate,
                        today = date == today,
                        eventColors = eventColorsByDate[date].orEmpty(),
                        letterCount = letterCount,
                        letterDotColors = letterDotColorsByDate[date].orEmpty(),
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
    letterCount: Int,
    letterDotColors: List<Int> = emptyList(),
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
    val hasLetter = letterCount > 0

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

    val pillWidth = (cellWidth - 2.dp).coerceAtLeast(38.dp)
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
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.width(pillWidth - 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                DateMarkers(
                    selected = selected,
                    muted = !inMonth,
                    eventColors = eventColors,
                    letterCount = letterCount,
                    letterDotColors = letterDotColors,
                    maxSegments = 3,
                    maxDots = 4,
                    sideSlotWidth = 8.dp
                ) {
                    Text(
                        text = date.dayOfMonth.toString(),
                        color = contentColor,
                        style = LunaryTextStyles.CalendarDayNumber,
                        fontSize = (20f * textScale / fontScale).sp,
                        lineHeight = (22f * textScale / fontScale).sp,
                        fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Medium
                    )
                }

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
                        fontSize = ((if (cellWidth < 44.dp) 8.5f else 10f) * textScale / fontScale).sp,
                        lineHeight = ((if (cellWidth < 44.dp) 10f else 11.5f) * textScale / fontScale).sp,
                        fontWeight = if (hasHoliday) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
