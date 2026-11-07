package app.kalil.ui.components

import android.icu.text.NumberFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.text.BidiFormatter

/** Locale-aware integer formatting ("1,250"), isolated so it stays LTR inside RTL text (§11). */
@Composable
@ReadOnlyComposable
fun formatNumber(value: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return BidiFormatter.getInstance(locale).unicodeWrap(NumberFormat.getIntegerInstance(locale).format(value))
}

/**
 * Forces left-to-right rendering of times, ranges and numeric expressions ("12:30–14:00")
 * inside RTL text, so Hebrew layout does not reverse them (design-system §11).
 */
@Composable
@ReadOnlyComposable
fun ltr(text: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return BidiFormatter.getInstance(locale).unicodeWrap(text, androidx.core.text.TextDirectionHeuristicsCompat.LTR)
}

/**
 * Free text whose language is unknown (food names, Claude messages): paragraph direction follows
 * the text itself, so English text stays LTR in the Hebrew UI and vice versa.
 */
fun androidx.compose.ui.text.TextStyle.byContent() = copy(
    textDirection = androidx.compose.ui.text.style.TextDirection.Content,
)
