package app.kalil.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kalil.ui.components.FabSlots
import app.kalil.ui.components.FrameFabButton
import app.kalil.ui.components.LocalFabSlots
import app.kalil.ui.navigation.TopLevelDestination

/**
 * 014 T664 (D-109, screen map R2): the „+“ left Food for the frame. A rig that composes a tab's screen alone hosts the
 * frame's FAB here — the same slots and the same button `KalilScaffold` draws, at the bottom end below the screen (the
 * frame's bottom stack: the screen never sits under it) — without the pill, whose tab names would add "Today"/"Food"
 * texts to the rig's tree.
 */
@Composable
fun FabFrame(
    modifier: Modifier = Modifier,
    tab: TopLevelDestination = TopLevelDestination.FOOD,
    content: @Composable () -> Unit,
) {
    val slots = remember { FabSlots() }
    Column(modifier) {
        Box(Modifier.weight(1f)) { CompositionLocalProvider(LocalFabSlots provides slots) { content() } }
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.CenterEnd) {
            FrameFabButton(slots, tab)
        }
    }
}

/** The app's real frame around one tab's screen (014 FR-V10): the pill, the „+“ and the measured bottom padding. */
@Composable
fun InFrame(
    tab: TopLevelDestination = TopLevelDestination.FOOD,
    changeBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    app.kalil.ui.components.KalilScaffold(selected = tab, onSelect = {}, changeBar = changeBar) { padding ->
        Box(Modifier.padding(padding)) { content() }
    }
}
