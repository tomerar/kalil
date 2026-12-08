package app.kalil.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * design-system v2 §F shape scale (replaces ad-hoc radii): extraSmall 8 · small 12 · medium 16 · large 24 ·
 * largeIncreased 28 · extraLarge 32 · full (pill); 014 adds fab 22 and hero 40. material3 1.4 has no largeIncreased
 * slot → [KalilShapeScale].
 */
object KalilShapeScale {
    val extraSmall = RoundedCornerShape(8.dp)
    val small = RoundedCornerShape(12.dp)
    val medium = RoundedCornerShape(16.dp)
    val large = RoundedCornerShape(24.dp)
    val largeIncreased = RoundedCornerShape(28.dp)
    val extraLarge = RoundedCornerShape(32.dp)
    val full = CircleShape

    /** 014 FR-V02 (A-29): the „+“ FAB, 22. */
    val fab = RoundedCornerShape(22.dp)

    /** 014 FR-V02 (A-29): hero media, 40. */
    val hero = RoundedCornerShape(40.dp)
}

val KalilShapes = Shapes(
    extraSmall = KalilShapeScale.extraSmall,
    small = KalilShapeScale.small,
    medium = KalilShapeScale.medium,
    large = KalilShapeScale.large,
    extraLarge = KalilShapeScale.extraLarge,
)

/** Cards and tiles = largeIncreased (28) — 014 FR-V02, A-29 (was large 24). */
val CardShape = KalilShapeScale.largeIncreased

/** Hero & NextActionCard = largeIncreased (28). */
val HeroShape = KalilShapeScale.largeIncreased

/** Chips 12. */
val ChipShape = KalilShapeScale.small
val ThumbShape = KalilShapeScale.medium

/** Sheets top = extraLarge (32). */
val SheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
