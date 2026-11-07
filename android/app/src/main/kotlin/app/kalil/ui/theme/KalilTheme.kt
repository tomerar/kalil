package app.kalil.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Kalil theme (design-system §3–§7). Brand colors are fixed (no dynamic color by default) so
 * data colors stay learnable. [trueBlack] = optional OLED setting for dark mode.
 */
@Composable
fun KalilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    trueBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = when {
        darkTheme && trueBlack -> KalilDarkColors.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
        )
        darkTheme -> KalilDarkColors
        else -> KalilLightColors
    }
    CompositionLocalProvider(
        LocalKalilDataColors provides if (darkTheme) KalilDataColorsDark else KalilDataColorsLight,
    ) {
        MaterialTheme(
            colorScheme = colors,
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
