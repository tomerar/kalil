package app.kalil.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.ui.theme.HeroShape

/** The single spotlight (workout / micro-workout / meal window / Claude note): the only slot that changes. */
@Composable
fun SpotlightTile(
    icon: ImageVector,
    title: String,
    body: String,
    accent: Color,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    /** The whole tile opens the same place as its button (DR-28: the Claude note → the feed). */
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    bodyMaxLines: Int = Int.MAX_VALUE,
    /** 013 A-21: a bubble in place of [icon] (Today's CALM hero only; decorative). */
    bubble: BubbleKind? = null,
    /** 014 T684 (BUG-152): what TalkBack says for a button whose label alone is not a name („+1“). */
    actionDescription: String? = null,
) {
    Surface(
        shape = HeroShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth().then(
            if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier,
        ),
    ) {
        // FT-11: at large text (≥ 150 %) the button goes under the words, full width — nothing is squeezed and a
        // word like "Claude" never breaks in the middle.
        val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale >= STACK_FONT_SCALE
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (bubble != null) KalilBubble(bubble, BubbleSize.MEDIUM) else Icon(icon, null, tint = accent)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = bodyMaxLines,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                if (actionLabel != null && !stacked) SpotlightButton(actionLabel, onAction, Modifier, actionDescription)
            }
            if (actionLabel != null && stacked) {
                SpotlightButton(actionLabel, onAction, Modifier.fillMaxWidth(), actionDescription)
            }
        }
    }
}

@Composable
private fun SpotlightButton(label: String, onClick: () -> Unit, modifier: Modifier, description: String?) {
    val named = description?.let { d -> Modifier.semantics { contentDescription = d } } ?: Modifier
    FilledTonalButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp).then(named)) { Text(label) }
}

/** FT-11: from this font scale the spotlight's button sits under its text (as Today's one-column layout, §E). */
const val STACK_FONT_SCALE = 1.5f
