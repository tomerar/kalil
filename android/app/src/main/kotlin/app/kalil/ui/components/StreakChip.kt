package app.kalil.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.ChipShape
import app.kalil.ui.theme.KalilTheme

/**
 * Flame + count with its unit (design-system §8) — the fasting streak (DR-05; completed fasts in a row). 005 T478
 * (A-7, P1): [unitText] is the visible count with its unit ("3 fasts"), [label] the sentence TalkBack reads. 008
 * FR-E63: the logging streak is retired (consistency, `ConsistencyChip`), so this chip has no freeze and no tap.
 */
@Composable
fun StreakChip(unitText: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.clearAndSetSemantics { contentDescription = label }.heightIn(min = 32.dp),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.LocalFireDepartment,
                null,
                tint = KalilTheme.data.calories,
                modifier = Modifier.size(18.dp),
            )
            Text(unitText, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@KalilPreviews
@Composable
private fun StreakChipPreview() = KalilTheme {
    StreakChip(
        pluralStringResource(R.plurals.fast_streak_short, 3, 3),
        pluralStringResource(R.plurals.fast_streak_cd, 3, 3),
    )
}
