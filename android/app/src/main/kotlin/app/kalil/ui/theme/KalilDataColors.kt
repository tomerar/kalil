package app.kalil.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic data-viz colors (design-system §3.2). Identical meaning everywhere; used for
 * shapes only — labels stay in onSurface. "Over target" = [caloriesOver], never red.
 */
@Immutable
data class KalilDataColors(
    val calories: Color,
    val caloriesOver: Color,
    val protein: Color,
    val carbs: Color,
    val fat: Color,
    val water: Color,
    val fasting: Color,
    val movement: Color,
    val weightTrend: Color,
    val claude: Color,
    /** v2: AA-safe tones for text/buttons where the shape tone is too light (design-system v2 §B). */
    val waterStrong: Color,
    val movementStrong: Color,
)

val KalilDataColorsLight = KalilDataColors(
    // v2 "strong" light tones: graphics ≥ 3:1 on the card surface (WCAG 1.4.11).
    calories = Color(0xFFC8742A),
    caloriesOver = Color(0xFFA85F1F), // darker shade of the same amber
    protein = Color(0xFF7A5AF8),
    carbs = Color(0xFF2B86B3),
    fat = Color(0xFFA87E00),
    water = Color(0xFF2E86DE),
    fasting = Color(0xFF4C5FD5),
    movement = Color(0xFFE35D6A),
    weightTrend = Color(0xFF2F8F6B),
    claude = Color(0xFFC46A43),
    waterStrong = Color(0xFF1F63A8),
    movementStrong = Color(0xFFA3303E),
)

val KalilDataColorsDark = KalilDataColors(
    calories = Color(0xFFF2A766),
    caloriesOver = Color(0xFFC77B36),
    protein = Color(0xFFA48BFF),
    carbs = Color(0xFF74C3E6),
    fat = Color(0xFFF0C64A),
    water = Color(0xFF62A8F0),
    fasting = Color(0xFF8291F0),
    movement = Color(0xFFF08A94),
    weightTrend = Color(0xFF5FC29A),
    claude = Color(0xFFE39470),
    waterStrong = Color(0xFF62A8F0),
    movementStrong = Color(0xFFF08A94),
)

val LocalKalilDataColors = staticCompositionLocalOf { KalilDataColorsLight }
