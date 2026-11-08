package app.kalil.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * design-system v2 §F shape scale (replaces ad-hoc radii): extraSmall 8 · small 12 · medium 16 · large 24 ·
 * largeIncreased 28 · extraLarge 32 · full (pill). material3 1.4 has no largeIncreased slot → [KalilShapeScale].
 */
object KalilShapeScale {
    val extraSmall = RoundedCornerShape(8.dp)
    val small = RoundedCornerShape(12.dp)
    val medium = RoundedCornerShape(16.dp)
    val large = RoundedCornerShape(24.dp)
    val largeIncreased = RoundedCornerShape(28.dp)
    val extraLarge = RoundedCornerShape(32.dp)
    val full = CircleShape
}

val KalilShapes = Shapes(
    extraSmall = KalilShapeScale.extraSmall,
    small = KalilShapeScale.small,
    medium = KalilShapeScale.medium,
    large = KalilShapeScale.large,
    extraLarge = KalilShapeScale.extraLarge,
)

/** Tiles = large (24). */
val CardShape = KalilShapeScale.large

/** Hero & NextActionCard = largeIncreased (28). */
val HeroShape = KalilShapeScale.largeIncreased

/** Chips 12. */
val ChipShape = KalilShapeScale.small
val ThumbShape = KalilShapeScale.medium

/** Sheets top = extraLarge (32). */
val SheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
