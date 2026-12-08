package app.kalil.ui.components

import android.icu.text.NumberFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.withStyle
import androidx.core.text.BidiFormatter

/** Locale-aware integer formatting ("1,250"), isolated so it stays LTR inside RTL text (§11). */
@Composable
@ReadOnlyComposable
fun formatNumber(value: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return BidiFormatter.getInstance(locale).unicodeWrap(NumberFormat.getIntegerInstance(locale).format(value))
}

/**
 * 013 review PT-1: a weekly pace in kg as the locale writes it, up to two decimals („0.75“) — the pace slider moves in
 * 0.05 steps, so Settings, the safety check and „איך קליל מחשב“ all show the same number. Not isolated: the caller
 * wraps it ([ltr] or [isolate]) as its line needs.
 */
@Composable
@ReadOnlyComposable
fun formatPace(kg: Double): String =
    java.text.NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply {
        maximumFractionDigits = 2
    }.format(kg)

/** DR-30: a compact, localized number for tiles ("8.4k" / "8.4 אלף", design-system v2 §G), bidi-isolated. */
@Composable
@ReadOnlyComposable
fun formatCompact(value: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return BidiFormatter.getInstance(locale).unicodeWrap(app.kalil.core.today.CompactNumber.format(value, locale))
}

/**
 * „07:05“: a minute of the day (wrapping past midnight), 24 h with Latin digits — every clock time Kalil shows (014
 * review PT-05: one helper for Food, Settings, the fasting tile and the Fasting area).
 */
internal fun hhmm(minuteOfDay: Int): String {
    val m = Math.floorMod(minuteOfDay, DAY_MINUTES)
    return "%02d:%02d".format(java.util.Locale.ROOT, m / HOUR_MINUTES, m % HOUR_MINUTES)
}

private const val DAY_MINUTES = 24 * 60
private const val HOUR_MINUTES = 60

/** „4.11“ — day.month, the app's short date (copy.md §Rules; review PT-10: the one "d.M"). */
fun shortDate(day: java.time.LocalDate): String = "${day.dayOfMonth}.${day.monthValue}"

/**
 * F1-35c (H3-10): a number as typed in a food field, ready for `toDoubleOrNull`. "," is a decimal separator ("12,5")
 * except where it groups thousands as English and Hebrew write them ("1,200", "12,500": a lead of 1–3 digits that is
 * not 0, then groups of exactly three) — that is 1,200, never 1.2.
 */
fun typedDecimal(text: String): String {
    val t = text.trim()
    return if (THOUSANDS.matches(t)) t.replace(",", "") else t.replace(',', '.')
}

private val THOUSANDS = Regex("""[1-9][0-9]{0,2}(,[0-9]{3})+""")

/** F1-24b: one of the typed [grams] (protein, carbs, fat) above the per-item cap — every item editor's rule. */
fun macrosAboveMax(vararg grams: String): Boolean = grams.any {
    (typedDecimal(it).toDoubleOrNull() ?: 0.0) > app.kalil.core.food.NutritionValidator.MAX_MACRO_G
}

/**
 * 003 U-D-17: a number with its unit ("92.4 kg", "1,250 ml") as one bidi-isolated run (FSI…PDI) — in Hebrew it
 * always reads "92.4 ק״ג" and never trades places with the words around it.
 */
fun isolate(text: String): String = if (text.isEmpty()) text else "\u2068$text\u2069"

/**
 * Forces left-to-right rendering of times, ranges and numeric expressions ("12:30–14:00")
 * inside RTL text, so Hebrew layout does not reverse them (design-system §11).
 */
@Composable
@ReadOnlyComposable
fun ltr(text: String): String {
    val rtl = android.text.TextUtils.getLayoutDirectionFromLocale(LocalConfiguration.current.locales[0]) ==
        android.view.View.LAYOUT_DIRECTION_RTL
    return if (rtl) ltrRun(text) else text
}

/**
 * T453 (bug since 1.0): the old BidiFormatter wrap kept each inner number's own marks (a trailing RLM in Hebrew),
 * so "1,130 / 1,950" drew as "1,950 / 1,130". One LRI…PDI isolate around the run, inner marks removed.
 */
fun ltrRun(text: String): String =
    if (text.isEmpty()) text else "\u2066" + text.filterNot { it in BIDI_MARKS } + "\u2069"

/** „6:40“: hours and minutes of a duration, always H:MM (bidi-isolated by the caller; T634 PT-3). */
fun hoursMinutes(minutes: Int): String =
    "%d:%02d".format(java.util.Locale.ROOT, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)

private const val MINUTES_PER_HOUR = 60

/** A date as the locale writes it in full-ish form („6 בדצמ׳ 2026“, "Dec 6, 2026"). */
@Composable
@ReadOnlyComposable
fun mediumDate(day: java.time.LocalDate): String = day.format(
    java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
        .withLocale(LocalConfiguration.current.locales[0]),
)

/** T634 PT-9: „היום“ / „אתמול“ for [today] and the day before, else [mediumDate]. */
@Composable
@ReadOnlyComposable
fun relativeDayLabel(day: java.time.LocalDate, today: java.time.LocalDate): String = when (day) {
    today -> androidx.compose.ui.res.stringResource(app.kalil.R.string.day_label_today)
    today.minusDays(1) -> androidx.compose.ui.res.stringResource(app.kalil.R.string.day_label_yesterday)
    else -> mediumDate(day)
}

/** T634 PT-9: the clock time [epochMillis] started at in [zone], short form, one LTR run in RTL („07:10“). */
@Composable
@ReadOnlyComposable
fun startTimeText(epochMillis: Long, zone: java.time.ZoneId): String = ltr(
    java.time.Instant.ofEpochMilli(epochMillis).atZone(zone).format(
        java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT)
            .withLocale(LocalConfiguration.current.locales[0]),
    ),
)

/**
 * P5-06 (BUG-085): a signed number („-0.4“, „+1.2“) as one LTR run with an LRM before its sign, inside the isolate —
 * where a renderer ignores the isolate, the LRM is still a strong L before the sign, so it never reads „0.4-“.
 */
fun signedRun(text: String): String =
    if (text.isEmpty()) text else "\u2066\u200E" + text.filterNot { it in BIDI_MARKS } + "\u2069"

/** [signedRun] in a right-to-left locale, the text as is otherwise (like [ltr]). */
@Composable
@ReadOnlyComposable
fun signedLtr(text: String): String {
    val rtl = android.text.TextUtils.getLayoutDirectionFromLocale(LocalConfiguration.current.locales[0]) ==
        android.view.View.LAYOUT_DIRECTION_RTL
    return if (rtl) signedRun(text) else text
}

private const val BIDI_MARKS = "\u200E\u200F\u202A\u202B\u202C\u202D\u202E\u2066\u2067\u2068\u2069"

/**
 * Free text whose language is unknown (food names, Claude messages): paragraph direction follows
 * the text itself, so English text stays LTR in the Hebrew UI and vice versa.
 */
fun androidx.compose.ui.text.TextStyle.byContent() = copy(
    textDirection = androidx.compose.ui.text.style.TextDirection.Content,
)

private const val BULLET = "- "

private val MD_TOKEN = Regex("""\*\*(.+?)\*\*|__(.+?)__|\*(.+?)\*|_(.+?)_|`(.+?)`|\[(.+?)]\((.+?)\)""")

/**
 * The light Markdown Claude uses in `bodyMd` (bold, italic, code, links, list dashes, headings)
 * as styled text — never raw asterisks. Anything else stays plain.
 */
@Suppress("DestructuringDeclarationWithTooManyEntries") // one name per regex alternative reads best
fun markdownLite(md: String): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    val lines = md.trim().lines().map { line ->
        line.trimStart().let { t ->
            when {
                t.startsWith("#") -> t.trimStart('#').trim()
                t.startsWith("- ") || t.startsWith("* ") -> "• " + t.substring(BULLET.length)
                else -> line
            }
        }
    }
    val text = lines.joinToString("\n")
    var last = 0
    for (m in MD_TOKEN.findAll(text)) {
        append(text.substring(last, m.range.first))
        val (bold1, bold2, italic1, italic2, code, link) = m.destructured
        when {
            bold1.isNotEmpty() || bold2.isNotEmpty() -> withStyle(
                androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
            ) { append(bold1.ifEmpty { bold2 }) }
            italic1.isNotEmpty() || italic2.isNotEmpty() -> withStyle(
                androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
            ) { append(italic1.ifEmpty { italic2 }) }
            code.isNotEmpty() -> append(code)
            else -> append(link)
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}
