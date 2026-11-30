package app.kalil.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.KalilTheme

/** 007 T526 (FR-M17): „הדבק“ highlighted now, and how to recompute it (each time the sheet / Add food is shown). */
@Immutable
class PasteHintState(val highlighted: Boolean, val refresh: () -> Unit)

/** Provided by KalilApp; none (tests, previews) = never highlighted. */
val LocalPasteHint = staticCompositionLocalOf { PasteHintState(false) {} }

/**
 * 007 T526 (FR-M16, A-27, Q-1): Snap and Paste as one row with two parts — main „📷 צלם ב-Claude“ at start (the camera
 * is an icon, not in the string), trailing „הדבק“ (TalkBack „הדבק מ-Claude“), each ≥ 48 dp. [highlighted] gives Paste a
 * tonal accent and „↩“ (never a requirement to paste).
 */
@Composable
fun ClaudeSplitRow(
    onSnap: () -> Unit,
    onPaste: () -> Unit,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    ) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            SplitPart(
                Modifier.weight(1f).testTag(SNAP_TAG),
                stringResource(R.string.capture_claude),
                onSnap,
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                Text(stringResource(R.string.capture_claude), modifier = Modifier.padding(start = 8.dp))
            }
            VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 8.dp))
            PasteTrailing(onPaste, highlighted)
        }
    }
}

/** The trailing part, also used by the "+" sheet's split row. */
@Composable
fun PasteTrailing(onPaste: () -> Unit, highlighted: Boolean, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.capture_paste_claude)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).fillMaxHeight().padding(4.dp).testTag(PASTE_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            // FR-M17: a tonal accent (and „↩“ in the text) — never color alone
            color = if (highlighted) colors.tertiaryContainer else colors.secondaryContainer,
            contentColor = if (highlighted) colors.onTertiaryContainer else colors.onSecondaryContainer,
            modifier = Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = label }
                .clickable(role = Role.Button, onClickLabel = label, onClick = onPaste),
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null)
                Text(
                    if (highlighted) {
                        stringResource(
                            R.string.paste_short_ready,
                        )
                    } else {
                        stringResource(R.string.paste_short)
                    },
                    modifier = Modifier.testTag(if (highlighted) PASTE_READY_TAG else PASTE_PLAIN_TAG),
                )
            }
        }
    }
}

@Composable
private fun SplitPart(
    modifier: Modifier,
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

const val SNAP_TAG = "claude-snap"
const val PASTE_TAG = "claude-paste"
const val PASTE_READY_TAG = "claude-paste-ready"
const val PASTE_PLAIN_TAG = "claude-paste-plain"

@KalilPreviews
@androidx.compose.runtime.Composable
private fun ClaudeSplitRowPreview() = KalilTheme {
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ClaudeSplitRow({}, {}, highlighted = false)
        ClaudeSplitRow({}, {}, highlighted = true)
    }
}
