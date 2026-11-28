package com.lunary.app.ui

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

fun weekdayShort(day: DayOfWeek, locale: Locale = Locale.getDefault()): String =
    day.getDisplayName(TextStyle.SHORT, locale)

fun weekdayLong(day: DayOfWeek, locale: Locale = Locale.getDefault()): String =
    day.getDisplayName(TextStyle.FULL, locale)

fun formatMonthTitle(year: Int, month: Int, locale: Locale = Locale.getDefault()): String {
    val date = LocalDate.of(year, month, 1)
    val pattern = if (locale.language == Locale.CHINESE.language) "yyyy 年 M 月" else "MMMM yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

fun formatDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val pattern = if (locale.language == Locale.CHINESE.language) "yyyy年M月d日" else "MMM d, yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

fun formatMonthDay(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val pattern = if (locale.language == Locale.CHINESE.language) "M月d日" else "MMM d"
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

fun formatTime(minutes: Int): String {
    val normalized = minutes.coerceIn(0, 23 * 60 + 59)
    return "%02d:%02d".format(normalized / 60, normalized % 60)
}

fun formatSelectedDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val monthDayStr = formatMonthDay(date, locale)
    val weekdayStr = weekdayLong(date.dayOfWeek, locale)
    return "$monthDayStr · $weekdayStr"
}
