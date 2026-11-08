package app.kalil.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 002 FR-D01 wrapper whose API mirrors material3 1.5's FloatingActionButtonMenu (expanded state + items):
 * camera on tap; long-press or the TalkBack action "More ways to log" opens Favorite · Barcode · Text ·
 * Water · Weight · Workout. Swaps to the material3 component when 1.5 is stable (T249).
 */
@Composable
fun KalilFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPrimary: () -> Unit,
    items: List<CaptureAction>,
    modifier: Modifier = Modifier,
) = CaptureFab(expanded, onExpandedChange, onPrimary, items, modifier)
