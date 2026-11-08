package app.kalil.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Kalil theme (design-system v2 §A, v1 §3–§7). Five curated themes × light/dark × contrast — no dynamic
 * color, so data colors stay learnable. [trueBlack] = optional OLED setting for dark mode.
 */
@Composable
fun KalilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    trueBlack: Boolean = false,
    theme: KalilThemeName = KalilThemeName.KALIL,
    contrast: KalilContrast = KalilContrast.STANDARD,
    content: @Composable () -> Unit,
) {
    val spec = KalilThemeSpec(theme, darkTheme, contrast, trueBlack)
    CompositionLocalProvider(LocalKalilDataColors provides spec.dataColors()) {
        MaterialTheme(
            colorScheme = spec.colorScheme(),
            typography = KalilTypography,
            shapes = KalilShapes,
            content = content,
        )
    }
}

/** Access to the semantic data-viz palette: `KalilTheme.data.water`. */
object KalilTheme {
    val data: KalilDataColors
        @Composable @ReadOnlyComposable
        get() = LocalKalilDataColors.current
}
