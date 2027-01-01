package com.lunary.app.data.export

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyJournalHtmlBuilderTest {

    private val sampleDoc = DailyJournalDocument(
        date = LocalDate.of(2026, 12, 30),
        lunarText = "丙午年冬月廿一",
        holidayText = "纪念日",
        events = listOf(
            DailyJournalEvent(
                id = "ev-1",
                title = "初遇纪念 <1>",
                emoji = "🌙",
                categoryName = "纪念日",
                metricLabel = "第 3 周年",
                colorArgb = 0xFF5B3F92.toInt(),
                locations = listOf(
                    DailyJournalLocation(
                        label = "西湖",
                        latitude = 30.2592,
                        longitude = 120.1306
                    )
                ),
                notes = "第一行\n第二行",
                imageDataUris = listOf("data:image/jpeg;base64,AAA"),
                otherAttachmentNames = listOf("voice.m4a")
            )
        ),
        letters = listOf(
            DailyJournalLetter(
                timeText = "21:30",
                sender = "Alice",
                recipient = "Bob",
                subject = "见字如面",
                content = "愿岁月温柔以待。",
                dotColorArgb = 0xFF8B5CF6.toInt()
            )
        )
    )

    @Test
    fun build_escapesHtmlAndIncludesSections() {
        val html = DailyJournalHtmlBuilder.build(
            document = sampleDoc,
            options = DailyExportOptions(),
            forWebView = false,
            locale = Locale.SIMPLIFIED_CHINESE
        )
        assertTrue(html.contains("初遇纪念 &lt;1&gt;"))
        assertTrue(html.contains("第 3 周年"))
        assertTrue(html.contains("data:image/jpeg;base64,AAA"))
        assertTrue(html.contains("voice.m4a"))
        assertTrue(html.contains("见字如面"))
        assertTrue(html.contains("愿岁月温柔以待。"))
        assertFalse(html.contains("file:///android_res/"))
    }

    @Test
    fun build_respectsFilterOptions() {
        val html = DailyJournalHtmlBuilder.build(
            document = sampleDoc,
            options = DailyExportOptions(
                includeEvents = true,
                includeLetters = false,
                includeImages = false
            ),
            forWebView = true,
            locale = Locale.SIMPLIFIED_CHINESE
        )
        assertTrue(html.contains("初遇纪念 &lt;1&gt;"))
        assertFalse(html.contains("data:image/jpeg;base64,AAA"))
        assertFalse(html.contains("见字如面"))
        assertTrue(html.contains("file:///android_res/font/lxgw_wenkai_lite.ttf"))
    }

    @Test
    fun build_appliesThemePaletteVariables() {
        val minimal = DailyJournalHtmlBuilder.build(
            document = sampleDoc,
            options = DailyExportOptions(theme = ExportTheme.MINIMAL_WHITE),
            forWebView = false,
            locale = Locale.SIMPLIFIED_CHINESE
        )
        val moonlight = DailyJournalHtmlBuilder.build(
            document = sampleDoc,
            options = DailyExportOptions(theme = ExportTheme.MOONLIGHT),
            forWebView = false,
            locale = Locale.SIMPLIFIED_CHINESE
        )
        assertTrue(minimal.contains("--sheet-bg: #FFFFFF"))
        assertTrue(moonlight.contains("--sheet-bg: #1B1528"))
    }

    @Test
    fun build_rendersCustomCollagePlacements() {
        val html = DailyJournalHtmlBuilder.build(
            document = sampleDoc,
            options = DailyExportOptions(
                photoLayouts = mapOf(
                    "ev-1" to listOf(
                        PhotoPlacement(
                            xFraction = 0.35f,
                            yFraction = 0.42f,
                            rotationDeg = -12.5f,
                            scale = 1.15f,
                            zIndex = 3
                        )
                    )
                )
            ),
            forWebView = false,
            locale = Locale.SIMPLIFIED_CHINESE
        )
        assertTrue(html.contains("collage-board"))
        assertTrue(html.contains("left: 35.00%"))
        assertTrue(html.contains("top: 42.00%"))
        assertTrue(html.contains("rotate(-12.5deg)"))
        assertTrue(html.contains("scale(1.15)"))
        assertTrue(html.contains("z-index: 3"))
    }

    @Test
    fun build_togglesLocationMapCard() {
        val withMap = DailyJournalHtmlBuilder.build(
            document = sampleDoc,
            options = DailyExportOptions(includeMap = true),
            forWebView = false,
            locale = Locale.SIMPLIFIED_CHINESE
        )
        val withoutMap = DailyJournalHtmlBuilder.build(
            document = sampleDoc,
            options = DailyExportOptions(includeMap = false),
            forWebView = false,
            locale = Locale.SIMPLIFIED_CHINESE
        )
        assertTrue(withMap.contains("<div class=\"map-card\">"))
        assertTrue(withMap.contains("30.2592° N, 120.1306° E"))
        assertFalse(withoutMap.contains("<div class=\"map-card\">"))
        assertTrue(withoutMap.contains("西湖"))
    }
}
