package app.kalil.ui.theme

import androidx.compose.material3.ColorScheme

/** The five curated themes (design-system v2 §A). Kalil is the default. */
enum class KalilThemeName { KALIL, FOREST, OCEAN, SUNSET, MONO }

/** Contrast level: standard / medium / high (follows the system on API 34+ unless overridden). */
enum class KalilContrast { STANDARD, MEDIUM, HIGH }

/** One concrete look: theme × light/dark × contrast (+ optional OLED black in dark). */
data class KalilThemeSpec(
    val theme: KalilThemeName = KalilThemeName.KALIL,
    val dark: Boolean = false,
    val contrast: KalilContrast = KalilContrast.STANDARD,
    val trueBlack: Boolean = false,
) {
    fun colorScheme(): ColorScheme = KalilSchemes.get(theme, contrast, dark).let {
        if (dark && trueBlack) {
            it.copy(
                background = androidx.compose.ui.graphics.Color.Black,
                surface = androidx.compose.ui.graphics.Color.Black,
                surfaceDim = androidx.compose.ui.graphics.Color.Black,
                surfaceContainerLowest = androidx.compose.ui.graphics.Color.Black,
            )
        } else {
            it
        }
    }

    fun dataColors(): KalilDataColors = if (dark) KalilDataColorsDark else KalilDataColorsLight
}
