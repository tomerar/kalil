package app.kalil.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** design-system §5: chips 12 dp, cards 24 dp, sheets 28 dp top; buttons are full pills (M3 default). */
val KalilShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val CardShape = RoundedCornerShape(24.dp)
val ChipShape = RoundedCornerShape(12.dp)
val ThumbShape = RoundedCornerShape(16.dp)
val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
