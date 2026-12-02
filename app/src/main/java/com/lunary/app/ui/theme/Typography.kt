package com.lunary.app.ui.theme

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.lunary.app.R

/**
 * Romantic and artistic font families for Lunary (月念).
 */

// 霞鹜文楷 (LXGW WenKai Lite) — 用于书信正文、日记、心情记录，充满纸质书写感与温润情意
val LxgwWenKaiFontFamily = FontFamily(
    Font(R.font.lxgw_wenkai_lite, FontWeight.Normal)
)

// Caveat — 随性浪漫英文手写体，适合情话、信件落款、英文便签
val CaveatFontFamily = FontFamily(
    Font(R.font.caveat, FontWeight.Normal)
)

// Playfair Display — 古典典雅衬线体，数字与大标题极富浪漫文学质感，适合日历数字、纪念日天数大数字
val PlayfairFontFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Medium),
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold)
)

// Quicksand — 柔和圆润现代无衬线体，适合清新可爱的辅助英文与标签
val QuicksandFontFamily = FontFamily(
    Font(R.font.quicksand, FontWeight.Normal),
    Font(R.font.quicksand, FontWeight.Medium),
    Font(R.font.quicksand, FontWeight.SemiBold)
)

/**
 * Semantic typography tokens tailored for romance & intimacy.
 */
object LunaryTextStyles {
    /** 书信详情正文样式：霞鹜文楷，舒适行间距与轻微字偶距，营造纸质慢信体验 */
    val LetterContent = TextStyle(
        fontFamily = LxgwWenKaiFontFamily,
        fontSize = 17.sp,
        lineHeight = 29.sp,
        letterSpacing = 0.5.sp
    )

    /** 书信标题/问候语样式 */
    val LetterTitle = TextStyle(
        fontFamily = LxgwWenKaiFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    )

    /** 纪念日天数大数字样式：Playfair Display 衬线等高数字 */
    val AnniversaryNumber = TextStyle(
        fontFamily = PlayfairFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "lnum",
        letterSpacing = (-0.5).sp
    )

    /** 日历日期数字：Playfair 衬线等高数字（lnum），去除了额外字体上下留白以保持与两侧标记居中对齐 */
    val CalendarDayNumber = TextStyle(
        fontFamily = PlayfairFontFamily,
        fontFeatureSettings = "lnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both
        )
    )
}
