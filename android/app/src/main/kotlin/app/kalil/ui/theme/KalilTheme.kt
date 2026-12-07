package app.kalil.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Kalil theme (design-system v2 §A, v1 §3–§7). Five curated themes × light/dark × contrast — no dynamic
 * color, so data colors stay learnable. No true black (002 clarification, DR-34).
 */
@Composable
fun KalilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    theme: KalilThemeName = KalilThemeName.KALIL,
    contrast: KalilContrast = KalilContrast.STANDARD,
    content: @Composable () -> Unit,
) {
    val spec = KalilThemeSpec(theme, darkTheme, contrast)
    CompositionLocalProvider(
        LocalKalilDataColors provides spec.dataColors(),
        LocalKalilAreaColors provides spec.areaColors(),
        LocalKalilType provides KalilTypeRoles,
    ) {
        // 014 FR-V03 (D-105, amends §P): the expressive motion scheme — controls (FAB, sheets, chips, the bubble, the
        // tray) may bounce; data never does (rings, bars, lines and counts use KalilMotion.value(), A-30). No M3
        // component that shows a value (progress indicators, slider) reads the scheme (A-23).
        MaterialExpressiveTheme(
            colorScheme = spec.colorScheme(),
            motionScheme = MotionScheme.expressive(),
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

    /** 014 FR-V02: Kalil's own type roles — `KalilTheme.type.heroNumber`. */
    val type: KalilType
        @Composable @ReadOnlyComposable
        get() = LocalKalilType.current

    /** 014 FR-V01: the area colour roles — `KalilTheme.area.water.text`. */
    val area: KalilAreaColors
        @Composable @ReadOnlyComposable
        get() = LocalKalilAreaColors.current
}
