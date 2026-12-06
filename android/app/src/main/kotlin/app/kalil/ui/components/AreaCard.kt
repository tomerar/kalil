package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.CardShape

/** The card's quick action: a real 48 dp button of its own, separate from the card's tap (ux §2.2). */
class AreaPill(
    val label: String,
    val onClick: () -> Unit,
    val description: String? = null,
    /** A test tag for the pill (the medication card's per-medication „נלקח“). */
    val tag: String? = null,
)

/**
 * 011 T611 (FR-H02, ux §2.2): `[icon] Title / one-line summary … [pill]`. A card summarizes and opens its area — it
 * never holds a list, never deletes and has no ⋮. TalkBack reads the card as one node („אוכל, …. פותח את אוכל“) and
 * the pill as a second one.
 */
@Composable
fun AreaCard(
    icon: ImageVector,
    title: String,
    summary: String,
    onOpen: () -> Unit,
    pill: AreaPill?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    /** A test tag on the card's open action (its own node). */
    openTag: String? = null,
) {
    val spoken = stringResource(R.string.a11y_area_card, title, summary)
    Surface(
        onClick = onOpen,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().testTag("area_card_$title"),
    ) {
        // P5-02 (BUG-080): at 200 % text a one-line pill beside the text squeezed the title („Movem/ent“, worst on a
        // closed day's „Day closed ✓ · Reopen“) — the pill moves under the text, at the end, as Progress stacks.
        val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale >= STACK_FONT_SCALE
        val body: @Composable (Modifier) -> Unit = { m ->
            Row(
                m.clearAndSetSemantics {
                    contentDescription = spoken
                    openTag?.let { testTag = it }
                    role = Role.Button
                    onClick {
                        onOpen()
                        true
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(12.dp), color = tint.copy(alpha = ICON_TILE_ALPHA)) {
                        Icon(icon, null, tint = tint, modifier = Modifier.padding(8.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        val pillButton: @Composable () -> Unit = {
            pill?.let { p ->
                FilledTonalButton(
                    onClick = p.onClick,
                    modifier = Modifier.heightIn(min = 48.dp).let { m ->
                        p.description?.let { d -> m.semantics { contentDescription = d } } ?: m
                    }.let { m -> p.tag?.let { m.testTag(it) } ?: m },
                ) { Text(p.label, maxLines = if (stacked) Int.MAX_VALUE else 1) }
            }
        }
        val padding = Modifier.heightIn(min = 72.dp).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
        if (stacked) {
            Column(padding, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                body(Modifier.fillMaxWidth())
                pillButton()
            }
        } else {
            Row(
                padding,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                body(Modifier.weight(1f))
                pillButton()
            }
        }
    }
}

private const val ICON_TILE_ALPHA = 0.14f
