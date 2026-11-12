package app.kalil.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.ChipShape
import app.kalil.ui.theme.KalilTheme

/**
 * Flame + count with its unit + freeze indicator (design-system §8). Streaks forgive misses (grace/freeze).
 * 005 T478 (A-7, P1): [unitText] is the visible count with its unit ("12 ימים", "3 fasts"); with [onClick] the chip is
 * a button (≥ 48 dp touch target, role Button, an action label) that opens the freeze explanation.
 */
@Composable
fun StreakChip(
    days: Int,
    freezeAvailable: Boolean,
    unitText: String,
    modifier: Modifier = Modifier,
    /** What the count is, for TalkBack (DR-05: the fasting streak counts fasts, not days). */
    label: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val cd = buildString {
        append(label ?: pluralStringResource(R.plurals.streak_days, days, days))
        if (freezeAvailable) append(". ").append(stringResource(R.string.streak_freeze_cd))
    }
    val openLabel = stringResource(R.string.streak_info_open)
    val tap = if (onClick == null) {
        Modifier
    } else {
        Modifier.minimumInteractiveComponentSize().clip(ChipShape)
            .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onClick)
    }
    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.clearAndSetSemantics {
            contentDescription = cd
            if (onClick != null) {
                role = Role.Button
                onClick(openLabel) {
                    onClick()
                    true
                }
            }
        }.then(tap).heightIn(min = 32.dp),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.LocalFireDepartment,
                null,
                tint = KalilTheme.data.calories,
                modifier = Modifier.size(18.dp),
            )
            Text(
                unitText,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp),
            )
            if (freezeAvailable) {
                Icon(
                    Icons.Rounded.AcUnit,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp).size(16.dp),
                )
            }
        }
    }
}

@KalilPreviews
@Composable
private fun StreakChipPreview() = KalilTheme {
    StreakChip(12, freezeAvailable = true, pluralStringResource(R.plurals.streak_days_short, 12, 12), onClick = {})
}
