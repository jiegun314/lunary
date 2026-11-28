package com.lunary.app.domain.date

import com.lunary.app.ui.LunarDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

data class Holiday(
    val id: String,
    val nameZh: String,
    val nameEn: String
) {
    fun name(locale: Locale = Locale.getDefault()): String {
        return if (locale.language == Locale.CHINESE.language) nameZh else nameEn
    }
}

object HolidayCalculator {

    fun getHolidays(
        date: LocalDate,
        showChinese: Boolean = true,
        showWestern: Boolean = true
    ): List<Holiday> {
        val list = mutableListOf<Holiday>()

        if (showChinese) {
            // 1. 中国农历传统节日
            val (lMonth, lDay) = LunarDate.monthDay(date)
            if (LunarDate.isEveOfSpringFestival(date)) {
                list.add(Holiday("eve", "除夕", "NY Eve"))
            } else if (lMonth == 1 && lDay == 1) {
                list.add(Holiday("spring_fest", "春节", "Spring Fest"))
            } else if (lMonth == 1 && lDay == 15) {
                list.add(Holiday("lantern_fest", "元宵节", "Lantern Fest"))
            } else if (lMonth == 5 && lDay == 5) {
                list.add(Holiday("dragon_boat", "端午节", "Dragon Boat"))
            } else if (lMonth == 7 && lDay == 7) {
                list.add(Holiday("qixi", "七夕节", "Qixi"))
            } else if (lMonth == 8 && lDay == 15) {
                list.add(Holiday("mid_autumn", "中秋节", "Mid-Autumn"))
            } else if (lMonth == 9 && lDay == 9) {
                list.add(Holiday("chongyang", "重阳节", "Double Ninth"))
            } else if (lMonth == 12 && lDay == 8) {
                list.add(Holiday("laba", "腊八节", "Laba Fest"))
            }

            // 2. 中国公历主要节日
            val m = date.monthValue
            val d = date.dayOfMonth
            if (m == 1 && d == 1) list.add(Holiday("new_year", "元旦", "New Year's"))
            if (m == 3 && d == 8) list.add(Holiday("women_day", "妇女节", "Women's"))
            if (m == 5 && d == 1) list.add(Holiday("labor_day", "劳动节", "Labor Day"))
            if (m == 5 && d == 4) list.add(Holiday("youth_day", "青年节", "Youth Day"))
            if (m == 6 && d == 1) list.add(Holiday("children_day", "儿童节", "Children's"))
            if (m == 8 && d == 1) list.add(Holiday("army_day", "建军节", "Army Day"))
            if (m == 9 && d == 10) list.add(Holiday("teacher_day", "教师节", "Teachers'"))
            if (m == 10 && d == 1) list.add(Holiday("national_day", "国庆节", "National Day"))
        }

        if (showWestern) {
            val m = date.monthValue
            val d = date.dayOfMonth
            val dow = date.dayOfWeek

            // 1. 欧美固定公历节日
            if (m == 2 && d == 14) list.add(Holiday("valentine", "情人节", "Valentine's"))
            if (m == 4 && d == 1) list.add(Holiday("april_fools", "愚人节", "April Fools'"))
            if (m == 10 && d == 31) list.add(Holiday("halloween", "万圣节", "Halloween"))
            if (m == 12 && d == 24) list.add(Holiday("christmas_eve", "平安夜", "Xmas Eve"))
            if (m == 12 && d == 25) list.add(Holiday("christmas", "圣诞节", "Christmas"))

            // 2. 按规则浮动节日
            // 母亲节：5月第2个星期日
            if (m == 5 && dow == DayOfWeek.SUNDAY && (d - 1) / 7 == 1) {
                list.add(Holiday("mother_day", "母亲节", "Mother's Day"))
            }
            // 父亲节：6月第3个星期日
            if (m == 6 && dow == DayOfWeek.SUNDAY && (d - 1) / 7 == 2) {
                list.add(Holiday("father_day", "父亲节", "Father's Day"))
            }
            // 感恩节：11月第4个星期四
            if (m == 11 && dow == DayOfWeek.THURSDAY && (d - 1) / 7 == 3) {
                list.add(Holiday("thanksgiving", "感恩节", "Thanksgiving"))
            }
            // 复活节 (Easter Sunday)
            if (isEasterSunday(date)) {
                list.add(Holiday("easter", "复活节", "Easter"))
            }
        }

        return list
    }

    private fun isEasterSunday(date: LocalDate): Boolean {
        val year = date.year
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return date.monthValue == month && date.dayOfMonth == day
    }
}
