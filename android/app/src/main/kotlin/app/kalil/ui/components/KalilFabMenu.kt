package app.kalil.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 002 FR-D01 wrapper whose API mirrors material3 1.5's FloatingActionButtonMenu (expanded state + items). Tap opens
 * the „+“ sheet with every way to log ([items], the `captureActions` order); long-press or the TalkBack action
 * "Snap a meal" runs [onPrimary] (Claude). 014 T664: drawn by the frame ([KalilScaffold]) on all four tabs (D-109).
 */
@Composable
fun KalilFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPrimary: () -> Unit,
    items: List<CaptureAction>,
    modifier: Modifier = Modifier,
    /** 014 T671 (FR-V40): the save moment's ✓ in place of the „+“. */
    confirmed: Boolean = false,
) = CaptureFab(expanded, onExpandedChange, onPrimary, items, modifier, confirmed)
