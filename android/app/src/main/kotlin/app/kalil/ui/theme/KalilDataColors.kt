package app.kalil.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic data-viz colors (design-system §3.2). Identical meaning everywhere; used for
 * shapes only — labels stay in onSurface. Over target is the same accent (014 FR-V01: the ring's over-lap is
 * the accent at 40 %), never red.
 *
 * 014 T661 (FR-V01, A-33): the area fields ([calories], [water], [weightTrend], [movement], [fasting] and the
 * two strong tones) delegate to [KalilAreaColors], the one source of truth; macros and Claude stay here.
 */
@Immutable
data class KalilDataColors(
    val calories: Color,
    /** Retired by 014 FR-V01: no ring or bar paints it (`NoCaloriesOverTest`). Kept only as a named shade. */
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

val KalilDataColorsLight = areaDataColors(
    area = KalilAreaColorsLight,
    // v2 "strong" light tones: graphics ≥ 3:1 on the card surface (WCAG 1.4.11).
    caloriesOver = Color(0xFFA85F1F), // darker shade of the same amber
    protein = Color(0xFF7A5AF8),
    carbs = Color(0xFF2B86B3),
    fat = Color(0xFFA87E00),
    claude = Color(0xFFC46A43),
)

/** 014 plan §1.1: dark macros `#A07CFF / #2FA8C8 / #BE9220` (protein and carbs ΔE ≥ 15 apart on night). */
val KalilDataColorsDark = areaDataColors(
    area = KalilAreaColorsDark,
    caloriesOver = Color(0xFFC77B36),
    protein = Color(0xFFA07CFF),
    carbs = Color(0xFF2FA8C8),
    fat = Color(0xFFBE9220),
    claude = Color(0xFFE39470),
)

/** A-33: waterStrong = the water `button` role, movementStrong = the movement `text` role. */
private fun areaDataColors(
    area: KalilAreaColors,
    caloriesOver: Color,
    protein: Color,
    carbs: Color,
    fat: Color,
    claude: Color,
) = KalilDataColors(
    calories = area.food.accent,
    caloriesOver = caloriesOver,
    protein = protein,
    carbs = carbs,
    fat = fat,
    water = area.water.accent,
    fasting = area.fasting.accent,
    movement = area.movement.accent,
    weightTrend = area.weight.accent,
    claude = claude,
    waterStrong = area.water.button,
    movementStrong = area.movement.text,
)

val LocalKalilDataColors = staticCompositionLocalOf { KalilDataColorsLight }
