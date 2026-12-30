package com.lunary.app.data.export

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class DailyExportOptions(
    val includeEvents: Boolean = true,
    val includeLetters: Boolean = true,
    val includeImages: Boolean = true
)

data class DailyJournalEvent(
    val title: String,
    val emoji: String?,
    val categoryName: String?,
    val metricLabel: String?,
    val colorArgb: Int,
    val locations: List<String>,
    val notes: String,
    val imageDataUris: List<String>,
    val otherAttachmentNames: List<String>
)

data class DailyJournalLetter(
    val timeText: String,
    val sender: String,
    val recipient: String,
    val subject: String,
    val content: String,
    val dotColorArgb: Int
)

data class DailyJournalDocument(
    val date: LocalDate,
    val lunarText: String?,
    val holidayText: String?,
    val events: List<DailyJournalEvent>,
    val letters: List<DailyJournalLetter>
)

/**
 * Renders a single day's events and letters into a self-contained
 * "素雅信笺" (elegant stationery) HTML5 document suitable for both
 * WebView/PDF printing and standalone HTML sharing.
 */
object DailyJournalHtmlBuilder {

    fun build(
        document: DailyJournalDocument,
        options: DailyExportOptions,
        forWebView: Boolean = true,
        locale: Locale = Locale.getDefault()
    ): String {
        val isChinese = locale.language == Locale.CHINESE.language
        val date = document.date
        val monthYearText = if (isChinese) {
            date.format(DateTimeFormatter.ofPattern("yyyy 年 M 月", locale))
        } else {
            date.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        }
        val weekdayText = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        val dayNumber = date.dayOfMonth.toString().padStart(2, '0')
        val brandTitle = if (isChinese) "月念 · 纪念册" else "Lunary · Keepsake"
        val eventsHeading = if (isChinese) "纪念与日程" else "Moments & Events"
        val lettersHeading = if (isChinese) "往来书信" else "Letters"
        val emptyHeading = if (isChinese) "这一天暂无记录" else "No entries on this day"
        val footerText = if (isChinese) "由 月念 Lunary 温柔记录" else "Recorded gently with Lunary"

        val visibleEvents = if (options.includeEvents) document.events else emptyList()
        val visibleLetters = if (options.includeLetters) document.letters else emptyList()

        val fontFaces = if (forWebView) {
            """
            @font-face {
                font-family: 'LunaryKai';
                src: url('file:///android_res/font/lxgw_wenkai_lite.ttf');
            }
            @font-face {
                font-family: 'LunaryPlayfair';
                src: url('file:///android_res/font/playfair_display.ttf');
            }
            """.trimIndent()
        } else {
            ""
        }

        return buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html lang=\"${if (isChinese) "zh-CN" else "en"}\">")
            appendLine("<head>")
            appendLine("<meta charset=\"utf-8\">")
            appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
            appendLine("<title>${escapeHtml("$monthYearText $dayNumber")}</title>")
            appendLine("<style>")
            appendLine(fontFaces)
            appendLine(STATIONERY_CSS)
            appendLine("</style>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("<main class=\"sheet\">")

            // Cover header
            appendLine("<header class=\"cover\">")
            appendLine("  <div class=\"date-hero\">")
            appendLine("    <div class=\"day-num\">${escapeHtml(dayNumber)}</div>")
            appendLine("    <div class=\"date-meta\">")
            appendLine("      <div class=\"month-year\">${escapeHtml(monthYearText)} · ${escapeHtml(weekdayText)}</div>")
            if (!document.lunarText.isNullOrBlank() || !document.holidayText.isNullOrBlank()) {
                appendLine("      <div class=\"pills\">")
                document.lunarText?.takeIf { it.isNotBlank() }?.let {
                    appendLine("        <span class=\"pill\">${escapeHtml(it)}</span>")
                }
                document.holidayText?.takeIf { it.isNotBlank() }?.let {
                    appendLine("        <span class=\"pill pill-accent\">${escapeHtml(it)}</span>")
                }
                appendLine("      </div>")
            }
            appendLine("    </div>")
            appendLine("  </div>")
            appendLine("  <div class=\"seal\">${escapeHtml(brandTitle)}</div>")
            appendLine("</header>")

            if (visibleEvents.isEmpty() && visibleLetters.isEmpty()) {
                appendLine("<section class=\"empty-state\">${escapeHtml(emptyHeading)}</section>")
            }

            if (visibleEvents.isNotEmpty()) {
                appendLine("<section class=\"section\">")
                appendLine("  <h2 class=\"section-title\">${escapeHtml(eventsHeading)}</h2>")
                visibleEvents.forEach { event ->
                    appendEventHtml(this, event, options.includeImages)
                }
                appendLine("</section>")
            }

            if (visibleLetters.isNotEmpty()) {
                appendLine("<section class=\"section\">")
                appendLine("  <h2 class=\"section-title\">${escapeHtml(lettersHeading)}</h2>")
                visibleLetters.forEach { letter ->
                    appendLetterHtml(this, letter)
                }
                appendLine("</section>")
            }

            appendLine("<footer class=\"colophon\">${escapeHtml(footerText)} · ${escapeHtml(date.toString())}</footer>")
            appendLine("</main>")
            appendLine("</body>")
            appendLine("</html>")
        }
    }

    private fun appendEventHtml(
        sb: StringBuilder,
        event: DailyJournalEvent,
        includeImages: Boolean
    ) {
        val accentHex = argbToCssHex(event.colorArgb)
        sb.appendLine("<article class=\"event-card\" style=\"border-left-color: $accentHex;\">")
        sb.appendLine("  <div class=\"event-head\">")
        sb.appendLine("    <div class=\"event-title-wrap\">")
        event.emoji?.takeIf { it.isNotBlank() }?.let {
            sb.appendLine("      <span class=\"event-emoji\">${escapeHtml(it)}</span>")
        }
        sb.appendLine("      <h3 class=\"event-title\">${escapeHtml(event.title)}</h3>")
        sb.appendLine("    </div>")
        event.metricLabel?.takeIf { it.isNotBlank() }?.let {
            sb.appendLine("    <span class=\"metric-badge\">${escapeHtml(it)}</span>")
        }
        sb.appendLine("  </div>")

        val metaParts = buildList {
            event.categoryName?.takeIf { it.isNotBlank() }?.let { add(it) }
            event.locations.forEach { loc -> if (loc.isNotBlank()) add("📍 $loc") }
        }
        if (metaParts.isNotEmpty()) {
            sb.appendLine("  <div class=\"event-meta\">${escapeHtml(metaParts.joinToString("  ·  "))}</div>")
        }

        if (event.notes.isNotBlank()) {
            sb.appendLine("  <p class=\"event-notes\">${escapeHtml(event.notes).replace("\n", "<br>")}</p>")
        }

        if (includeImages && event.imageDataUris.isNotEmpty()) {
            val gridClass = if (event.imageDataUris.size == 1) "photo-grid single" else "photo-grid"
            sb.appendLine("  <div class=\"$gridClass\">")
            event.imageDataUris.forEach { dataUri ->
                sb.appendLine("    <figure class=\"polaroid\"><img src=\"$dataUri\" alt=\"photo\"></figure>")
            }
            sb.appendLine("  </div>")
        }

        if (event.otherAttachmentNames.isNotEmpty()) {
            sb.appendLine("  <div class=\"attachment-pills\">")
            event.otherAttachmentNames.forEach { name ->
                sb.appendLine("    <span class=\"att-pill\">📎 ${escapeHtml(name)}</span>")
            }
            sb.appendLine("  </div>")
        }
        sb.appendLine("</article>")
    }

    private fun appendLetterHtml(sb: StringBuilder, letter: DailyJournalLetter) {
        val dotHex = argbToCssHex(letter.dotColorArgb)
        val partyText = listOf(letter.sender, letter.recipient)
            .filter { it.isNotBlank() }
            .joinToString(" → ")
        sb.appendLine("<article class=\"letter-card\">")
        sb.appendLine("  <div class=\"letter-postmark\">")
        sb.appendLine("    <span class=\"letter-dot\" style=\"background: $dotHex;\"></span>")
        if (partyText.isNotBlank()) {
            sb.appendLine("    <span class=\"letter-parties\">${escapeHtml(partyText)}</span>")
        }
        sb.appendLine("    <span class=\"letter-time\">${escapeHtml(letter.timeText)}</span>")
        sb.appendLine("  </div>")
        if (letter.subject.isNotBlank()) {
            sb.appendLine("  <h3 class=\"letter-subject\">${escapeHtml(letter.subject)}</h3>")
        }
        if (letter.content.isNotBlank()) {
            sb.appendLine("  <div class=\"letter-body\">${escapeHtml(letter.content).replace("\n", "<br>")}</div>")
        }
        sb.appendLine("</article>")
    }

    internal fun argbToCssHex(argb: Int): String =
        String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

    internal fun escapeHtml(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    private const val STATIONERY_CSS = """
        @page {
            size: A4;
            margin: 12mm;
        }
        * {
            box-sizing: border-box;
        }
        body {
            margin: 0;
            padding: 16px;
            background: #F4EFE6;
            color: #2D2724;
            font-family: 'LunaryKai', 'Noto Serif SC', 'Kaiti SC', 'STKaiti', 'KaiTi', Georgia, serif;
            -webkit-print-color-adjust: exact;
            print-color-adjust: exact;
        }
        .sheet {
            max-width: 700px;
            margin: 0 auto;
            background: #FAF6F0;
            border: 1px solid #E5DCCD;
            border-radius: 18px;
            padding: 28px 24px 22px;
            box-shadow: 0 8px 28px rgba(61, 47, 36, 0.06);
        }
        .cover {
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            gap: 12px;
            padding-bottom: 18px;
            border-bottom: 1px solid #E5DCCD;
            margin-bottom: 22px;
        }
        .date-hero {
            display: flex;
            align-items: center;
            gap: 14px;
        }
        .day-num {
            font-family: 'LunaryPlayfair', Georgia, serif;
            font-size: 46px;
            font-weight: 700;
            line-height: 1;
            color: #4A3869;
            letter-spacing: -1px;
        }
        .month-year {
            font-size: 15px;
            font-weight: 600;
            color: #3D3530;
            margin-bottom: 6px;
        }
        .pills {
            display: flex;
            flex-wrap: wrap;
            gap: 6px;
        }
        .pill {
            display: inline-block;
            font-size: 12px;
            padding: 2px 9px;
            border-radius: 999px;
            background: #EFE8DC;
            color: #63584F;
        }
        .pill-accent {
            background: #ECE2F6;
            color: #5B3F92;
        }
        .seal {
            font-size: 11px;
            letter-spacing: 1px;
            color: #7D6E63;
            border: 1px solid #D9CEBE;
            border-radius: 999px;
            padding: 4px 10px;
            white-space: nowrap;
        }
        .section {
            margin-bottom: 22px;
        }
        .section-title {
            font-size: 13px;
            font-weight: 600;
            letter-spacing: 1.5px;
            color: #7A6B5F;
            margin: 0 0 12px 2px;
        }
        .event-card {
            background: #FFFDF9;
            border: 1px solid #EAE1D3;
            border-left: 4px solid #5B3F92;
            border-radius: 12px;
            padding: 14px 16px;
            margin-bottom: 12px;
            break-inside: avoid;
        }
        .event-head {
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            gap: 10px;
        }
        .event-title-wrap {
            display: flex;
            align-items: center;
            gap: 6px;
            min-width: 0;
        }
        .event-emoji {
            font-size: 18px;
            line-height: 1.2;
        }
        .event-title {
            margin: 0;
            font-size: 17px;
            font-weight: 600;
            color: #2A2320;
        }
        .metric-badge {
            flex-shrink: 0;
            font-size: 12px;
            padding: 2px 9px;
            border-radius: 999px;
            background: #EFE7FA;
            color: #5B3F92;
            font-weight: 600;
        }
        .event-meta {
            margin-top: 6px;
            font-size: 12.5px;
            color: #786C62;
        }
        .event-notes {
            margin: 10px 0 0;
            font-size: 14.5px;
            line-height: 1.75;
            color: #3C342F;
        }
        .photo-grid {
            display: grid;
            grid-template-columns: repeat(2, 1fr);
            gap: 10px;
            margin-top: 12px;
        }
        .photo-grid.single {
            grid-template-columns: 1fr;
        }
        .polaroid {
            margin: 0;
            padding: 6px;
            background: #FFFFFF;
            border: 1px solid #E8DFD2;
            border-radius: 8px;
            box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
            break-inside: avoid;
        }
        .polaroid img {
            display: block;
            width: 100%;
            max-height: 320px;
            object-fit: cover;
            border-radius: 4px;
        }
        .attachment-pills {
            display: flex;
            flex-wrap: wrap;
            gap: 6px;
            margin-top: 10px;
        }
        .att-pill {
            font-size: 12px;
            padding: 3px 9px;
            border-radius: 8px;
            background: #F4EFE6;
            color: #655950;
        }
        .letter-card {
            background: #FFFDF9;
            border: 1px solid #E5DCCD;
            border-radius: 12px;
            padding: 16px 18px;
            margin-bottom: 12px;
            break-inside: avoid;
        }
        .letter-postmark {
            display: flex;
            align-items: center;
            gap: 8px;
            font-size: 12.5px;
            color: #786C62;
            padding-bottom: 8px;
            border-bottom: 1px dashed #E5DCCD;
            margin-bottom: 10px;
        }
        .letter-dot {
            width: 8px;
            height: 8px;
            border-radius: 50%;
            flex-shrink: 0;
        }
        .letter-parties {
            font-weight: 600;
            color: #4A3E36;
        }
        .letter-time {
            margin-left: auto;
            font-family: 'LunaryPlayfair', Georgia, serif;
        }
        .letter-subject {
            margin: 0 0 8px;
            font-size: 16px;
            font-weight: 600;
            color: #2A2320;
        }
        .letter-body {
            font-size: 15px;
            line-height: 1.85;
            color: #362F2B;
            word-break: break-word;
        }
        .empty-state {
            text-align: center;
            padding: 36px 12px;
            color: #8A7D72;
            font-size: 14px;
        }
        .colophon {
            margin-top: 20px;
            padding-top: 12px;
            border-top: 1px solid #EAE1D3;
            text-align: center;
            font-size: 11.5px;
            color: #8E8176;
            letter-spacing: 0.5px;
        }
        @media print {
            body {
                background: #FAF6F0;
                padding: 0;
            }
            .sheet {
                max-width: none;
                border: none;
                box-shadow: none;
                padding: 8px 6px;
            }
        }
    """
}
