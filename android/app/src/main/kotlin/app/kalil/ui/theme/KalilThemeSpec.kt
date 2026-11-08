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

/**
 * The contrast to use: the in-app override, or the phone's contrast setting (API 34+:
 * UiModeManager.contrast −1…1 → standard / medium ≥ 0.33 / high ≥ 0.66).
 */
fun resolveContrast(setting: String, context: android.content.Context): KalilContrast =
    KalilContrast.entries.firstOrNull { it.name == setting } ?: systemContrast(context)

private fun systemContrast(context: android.content.Context): KalilContrast {
    if (android.os.Build.VERSION.SDK_INT <
        android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    ) {
        return KalilContrast.STANDARD
    }
    val c = context.getSystemService(android.app.UiModeManager::class.java)?.contrast ?: 0f
    return when {
        c >= HIGH_FROM -> KalilContrast.HIGH
        c >= MEDIUM_FROM -> KalilContrast.MEDIUM
        else -> KalilContrast.STANDARD
    }
}

private const val MEDIUM_FROM = 0.33f
private const val HIGH_FROM = 0.66f
