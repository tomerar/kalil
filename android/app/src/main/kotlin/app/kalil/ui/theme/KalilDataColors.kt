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
)

val KalilDataColorsLight = KalilDataColors(
    calories = Color(0xFFE08A3C),
    caloriesOver = Color(0xFFA85F1F), // darker shade of the same amber
    protein = Color(0xFF7A5AF8),
    carbs = Color(0xFF3FA7D6),
    fat = Color(0xFFD9A400),
    water = Color(0xFF2E86DE),
    fasting = Color(0xFF4C5FD5),
    movement = Color(0xFFE35D6A),
    weightTrend = Color(0xFF2F8F6B),
    claude = Color(0xFFC46A43),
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
)

val LocalKalilDataColors = staticCompositionLocalOf { KalilDataColorsLight }
