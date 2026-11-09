package app.kalil.core.today

import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * DR-30: compact numbers for tiles (design-system v2 §G): "8k" / "8 אלף", "8.4k", "1.2M" / "1.2 מיליון".
 * Under 1,000 the number stays as it is. Decimals are truncated, never rounded up (a tile never shows more
 * than was done). The decimal separator follows the locale.
 */
object CompactNumber {
    private const val THOUSAND = 1_000L
    private const val MILLION = 1_000_000L
    private const val TENTHS = 10L
    private const val ONE_DECIMAL_BELOW = 10L

    fun format(value: Int, locale: Locale): String {
        val abs = kotlin.math.abs(value.toLong())
        val sign = if (value < 0) "-" else ""
        if (abs < THOUSAND) return value.toString()
        val hebrew = locale.language == "he" || locale.language == "iw"
        val (unit, suffix) = when {
            abs < MILLION -> THOUSAND to if (hebrew) " אלף" else "k"
            else -> MILLION to if (hebrew) " מיליון" else "M"
        }
        val whole = abs / unit
        val tenth = abs * TENTHS / unit % TENTHS
        val sep = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        val number = if (whole < ONE_DECIMAL_BELOW && tenth != 0L) "$whole$sep$tenth" else "$whole"
        return "$sign$number$suffix"
    }
}
