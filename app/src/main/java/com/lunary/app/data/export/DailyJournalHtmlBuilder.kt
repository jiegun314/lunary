package com.lunary.app.data.export

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class ExportTheme {
    STATIONERY,
    MINIMAL_WHITE,
    MOONLIGHT
}

data class PhotoPlacement(
    val xFraction: Float,
    val yFraction: Float,
    val rotationDeg: Float = 0f,
    val scale: Float = 1f,
    val zIndex: Int = 0
)

data class DailyExportOptions(
    val includeEvents: Boolean = true,
    val includeLetters: Boolean = true,
    val includeImages: Boolean = true,
    val includeMap: Boolean = true,
    val theme: ExportTheme = ExportTheme.STATIONERY,
    val photoLayouts: Map<String, List<PhotoPlacement>> = emptyMap()
)

data class DailyJournalLocation(
    val label: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class DailyJournalEvent(
    val id: String = "",
    val title: String,
    val emoji: String?,
    val categoryName: String?,
    val metricLabel: String?,
    val colorArgb: Int,
    val locations: List<DailyJournalLocation>,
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
            appendLine(themeVariablesCss(options.theme))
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
                    appendEventHtml(
                        sb = this,
                        event = event,
                        includeImages = options.includeImages,
                        includeMap = options.includeMap,
                        isChinese = isChinese,
                        placements = options.photoLayouts[event.id]
                    )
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
        includeImages: Boolean,
        includeMap: Boolean,
        isChinese: Boolean,
        placements: List<PhotoPlacement>? = null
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
            event.locations.forEach { loc -> if (loc.label.isNotBlank()) add("📍 ${loc.label}") }
        }
        if (metaParts.isNotEmpty()) {
            sb.appendLine("  <div class=\"event-meta\">${escapeHtml(metaParts.joinToString("  ·  "))}</div>")
        }

        if (event.notes.isNotBlank()) {
            sb.appendLine("  <p class=\"event-notes\">${escapeHtml(event.notes).replace("\n", "<br>")}</p>")
        }

        if (includeImages && event.imageDataUris.isNotEmpty()) {
            if (placements != null && placements.size == event.imageDataUris.size) {
                sb.appendLine("  <div class=\"collage-board\">")
                event.imageDataUris.forEachIndexed { index, dataUri ->
                    val p = placements[index]
                    val leftPct = String.format(Locale.US, "%.2f", (p.xFraction.coerceIn(0.05f, 0.95f)) * 100f)
                    val topPct = String.format(Locale.US, "%.2f", (p.yFraction.coerceIn(0.05f, 0.95f)) * 100f)
                    val rot = String.format(Locale.US, "%.1f", p.rotationDeg)
                    val scale = String.format(Locale.US, "%.2f", p.scale.coerceIn(0.5f, 1.6f))
                    sb.appendLine(
                        "    <figure class=\"polaroid collage-item\" style=\"left: $leftPct%; top: $topPct%; z-index: ${p.zIndex}; transform: translate(-50%, -50%) rotate(${rot}deg) scale($scale);\"><img src=\"$dataUri\" alt=\"photo\"></figure>"
                    )
                }
                sb.appendLine("  </div>")
            } else {
                val gridClass = if (event.imageDataUris.size == 1) "photo-grid single" else "photo-grid"
                sb.appendLine("  <div class=\"$gridClass\">")
                event.imageDataUris.forEach { dataUri ->
                    sb.appendLine("    <figure class=\"polaroid\"><img src=\"$dataUri\" alt=\"photo\"></figure>")
                }
                sb.appendLine("  </div>")
            }
        }

        if (includeMap) {
            val geoLocations = event.locations.filter { it.latitude != null && it.longitude != null }
            if (geoLocations.isNotEmpty()) {
                sb.appendLine("  <div class=\"location-maps\">")
                geoLocations.forEach { loc ->
                    appendLocationMapCard(sb, loc, accentHex, isChinese)
                }
                sb.appendLine("  </div>")
            }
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

    private fun appendLocationMapCard(
        sb: StringBuilder,
        loc: DailyJournalLocation,
        accentHex: String,
        isChinese: Boolean
    ) {
        val lat = loc.latitude ?: return
        val lon = loc.longitude ?: return
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        val coordText = String.format(
            Locale.US,
            "%.4f° %s, %.4f° %s",
            kotlin.math.abs(lat),
            latDir,
            kotlin.math.abs(lon),
            lonDir
        )
        val displayTitle = loc.label.ifBlank { coordText }
        val encodedName = java.net.URLEncoder.encode(displayTitle, "UTF-8")
        val mapUrl = "https://uri.amap.com/marker?position=${String.format(Locale.US, "%.6f,%.6f", lon, lat)}&name=$encodedName"
        val linkText = if (isChinese) "在地图中查看 ↗" else "Open in Map ↗"

        sb.appendLine("    <div class=\"map-card\">")
        sb.appendLine("      <div class=\"map-thumb\" aria-hidden=\"true\">")
        sb.appendLine("        <svg viewBox=\"0 0 120 84\" width=\"120\" height=\"84\" xmlns=\"http://www.w3.org/2000/svg\">")
        sb.appendLine("          <rect width=\"120\" height=\"84\" rx=\"8\" fill=\"var(--sheet-bg)\"/>")
        sb.appendLine("          <path d=\"M0 22 H120 M0 46 H120 M0 68 H120 M28 0 V84 M60 0 V84 M92 0 V84\" stroke=\"var(--border)\" stroke-width=\"0.8\" opacity=\"0.7\"/>")
        sb.appendLine("          <path d=\"M-6 62 Q 38 40, 62 42 T 126 18\" fill=\"none\" stroke=\"var(--border)\" stroke-width=\"3\" opacity=\"0.85\"/>")
        sb.appendLine("          <path d=\"M16 -4 Q 44 36, 76 58 T 118 88\" fill=\"none\" stroke=\"var(--border)\" stroke-width=\"2\" opacity=\"0.65\"/>")
        sb.appendLine("          <circle cx=\"60\" cy=\"42\" r=\"18\" fill=\"$accentHex\" fill-opacity=\"0.12\"/>")
        sb.appendLine("          <circle cx=\"60\" cy=\"42\" r=\"9\" fill=\"$accentHex\" fill-opacity=\"0.22\"/>")
        sb.appendLine("          <path d=\"M60 24 C53.4 24 48 29.4 48 36 C48 44.6 60 56 60 56 C60 56 72 44.6 72 36 C72 29.4 66.6 24 60 24 Z\" fill=\"$accentHex\"/>")
        sb.appendLine("          <circle cx=\"60\" cy=\"36\" r=\"4.2\" fill=\"#FFFFFF\"/>")
        sb.appendLine("        </svg>")
        sb.appendLine("      </div>")
        sb.appendLine("      <div class=\"map-info\">")
        sb.appendLine("        <div class=\"map-title\">${escapeHtml(displayTitle)}</div>")
        sb.appendLine("        <div class=\"map-coords\">${escapeHtml(coordText)}</div>")
        sb.appendLine("        <a class=\"map-link\" href=\"${escapeHtml(mapUrl)}\">${escapeHtml(linkText)}</a>")
        sb.appendLine("      </div>")
        sb.appendLine("    </div>")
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

    private fun themeVariablesCss(theme: ExportTheme): String = when (theme) {
        ExportTheme.STATIONERY -> """
            :root {
                --page-bg: #F4EFE6;
                --sheet-bg: #FAF6F0;
                --card-bg: #FFFDF9;
                --border: #E5DCCD;
                --text-main: #2D2724;
                --text-title: #2A2320;
                --text-body: #3C342F;
                --text-muted: #786C62;
                --day-num: #4A3869;
                --pill-bg: #EFE8DC;
                --pill-text: #63584F;
                --accent-bg: #ECE2F6;
                --accent-text: #5B3F92;
                --polaroid-bg: #FFFFFF;
                --shadow: rgba(61, 47, 36, 0.06);
                --print-bg: #FAF6F0;
            }
        """.trimIndent()

        ExportTheme.MINIMAL_WHITE -> """
            :root {
                --page-bg: #F5F5F7;
                --sheet-bg: #FFFFFF;
                --card-bg: #FFFFFF;
                --border: #E4E4E7;
                --text-main: #18181B;
                --text-title: #111113;
                --text-body: #27272A;
                --text-muted: #52525B;
                --day-num: #18181B;
                --pill-bg: #F4F4F5;
                --pill-text: #3F3F46;
                --accent-bg: #F4F4F5;
                --accent-text: #18181B;
                --polaroid-bg: #FFFFFF;
                --shadow: rgba(0, 0, 0, 0.04);
                --print-bg: #FFFFFF;
            }
        """.trimIndent()

        ExportTheme.MOONLIGHT -> """
            :root {
                --page-bg: #120E1B;
                --sheet-bg: #1B1528;
                --card-bg: #241D35;
                --border: #382E52;
                --text-main: #EDE7F6;
                --text-title: #F5F0FF;
                --text-body: #DDD5EB;
                --text-muted: #B0A3C7;
                --day-num: #D0BCFF;
                --pill-bg: #2E2544;
                --pill-text: #D2CADF;
                --accent-bg: #3D2E60;
                --accent-text: #E9DDFF;
                --polaroid-bg: #2B233F;
                --shadow: rgba(0, 0, 0, 0.35);
                --print-bg: #1B1528;
            }
        """.trimIndent()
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
            background: var(--page-bg);
            color: var(--text-main);
            font-family: 'LunaryKai', 'Noto Serif SC', 'Kaiti SC', 'STKaiti', 'KaiTi', Georgia, serif;
            -webkit-print-color-adjust: exact;
            print-color-adjust: exact;
        }
        .sheet {
            max-width: 700px;
            margin: 0 auto;
            background: var(--sheet-bg);
            border: 1px solid var(--border);
            border-radius: 18px;
            padding: 28px 24px 22px;
            box-shadow: 0 8px 28px var(--shadow);
        }
        .cover {
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            gap: 12px;
            padding-bottom: 18px;
            border-bottom: 1px solid var(--border);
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
            color: var(--day-num);
            letter-spacing: -1px;
        }
        .month-year {
            font-size: 15px;
            font-weight: 600;
            color: var(--text-main);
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
            background: var(--pill-bg);
            color: var(--pill-text);
        }
        .pill-accent {
            background: var(--accent-bg);
            color: var(--accent-text);
        }
        .seal {
            font-size: 11px;
            letter-spacing: 1px;
            color: var(--text-muted);
            border: 1px solid var(--border);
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
            color: var(--text-muted);
            margin: 0 0 12px 2px;
        }
        .event-card {
            background: var(--card-bg);
            border: 1px solid var(--border);
            border-left: 4px solid var(--accent-text);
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
            color: var(--text-title);
        }
        .metric-badge {
            flex-shrink: 0;
            font-size: 12px;
            padding: 2px 9px;
            border-radius: 999px;
            background: var(--accent-bg);
            color: var(--accent-text);
            font-weight: 600;
        }
        .event-meta {
            margin-top: 6px;
            font-size: 12.5px;
            color: var(--text-muted);
        }
        .event-notes {
            margin: 10px 0 0;
            font-size: 14.5px;
            line-height: 1.75;
            color: var(--text-body);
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
            background: var(--polaroid-bg);
            border: 1px solid var(--border);
            border-radius: 8px;
            box-shadow: 0 2px 8px var(--shadow);
            break-inside: avoid;
        }
        .polaroid img {
            display: block;
            width: 100%;
            max-height: 320px;
            object-fit: cover;
            border-radius: 4px;
        }
        .collage-board {
            position: relative;
            width: 100%;
            aspect-ratio: 4 / 3;
            margin-top: 12px;
            border-radius: 12px;
            background: var(--sheet-bg);
            border: 1px dashed var(--border);
            overflow: hidden;
            break-inside: avoid;
        }
        .collage-item {
            position: absolute;
            width: 44%;
        }
        .collage-item img {
            aspect-ratio: 4 / 3;
            max-height: none;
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
            background: var(--pill-bg);
            color: var(--pill-text);
        }
        .location-maps {
            display: flex;
            flex-direction: column;
            gap: 8px;
            margin-top: 12px;
        }
        .map-card {
            display: flex;
            align-items: center;
            gap: 12px;
            padding: 8px 12px 8px 8px;
            border-radius: 10px;
            background: var(--pill-bg);
            border: 1px solid var(--border);
            break-inside: avoid;
        }
        .map-thumb {
            flex-shrink: 0;
            line-height: 0;
            border-radius: 8px;
            overflow: hidden;
            border: 1px solid var(--border);
        }
        .map-info {
            min-width: 0;
            flex: 1;
        }
        .map-title {
            font-size: 14px;
            font-weight: 600;
            color: var(--text-title);
            word-break: break-word;
        }
        .map-coords {
            margin-top: 3px;
            font-family: 'LunaryPlayfair', Georgia, serif;
            font-size: 12px;
            color: var(--text-muted);
        }
        .map-link {
            display: inline-block;
            margin-top: 5px;
            font-size: 12px;
            color: var(--accent-text);
            text-decoration: none;
        }
        @media print {
            .map-link {
                display: none;
            }
        }
        .letter-card {
            background: var(--card-bg);
            border: 1px solid var(--border);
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
            color: var(--text-muted);
            padding-bottom: 8px;
            border-bottom: 1px dashed var(--border);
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
            color: var(--text-main);
        }
        .letter-time {
            margin-left: auto;
            font-family: 'LunaryPlayfair', Georgia, serif;
        }
        .letter-subject {
            margin: 0 0 8px;
            font-size: 16px;
            font-weight: 600;
            color: var(--text-title);
        }
        .letter-body {
            font-size: 15px;
            line-height: 1.85;
            color: var(--text-body);
            word-break: break-word;
        }
        .empty-state {
            text-align: center;
            padding: 36px 12px;
            color: var(--text-muted);
            font-size: 14px;
        }
        .colophon {
            margin-top: 20px;
            padding-top: 12px;
            border-top: 1px solid var(--border);
            text-align: center;
            font-size: 11.5px;
            color: var(--text-muted);
            letter-spacing: 0.5px;
        }
        @media print {
            body {
                background: var(--print-bg);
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
