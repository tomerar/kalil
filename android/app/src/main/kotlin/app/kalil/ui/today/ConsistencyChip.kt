package app.kalil.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.day.WeekBar
import app.kalil.core.day.WeekCount
import app.kalil.ui.components.ConsistencyBars
import app.kalil.ui.theme.ChipShape

/** „השבוע: 3 מתוך 3“ or, on the week's first day, „שבוע שעבר: 6/7“ (FR-E61, NC-1 (a)). */
@Composable
fun consistencyText(week: WeekCount): String = if (week.lastWeek) {
    stringResource(R.string.consistency_last_week, week.logged, week.of)
} else {
    stringResource(R.string.consistency_this_week, week.logged, week.of)
}

/**
 * 008 FR-E61: the header chip that replaced the logging streak — a neutral chip (no flame, no loss words); a tap opens
 * [ConsistencySheet]. TalkBack says the days in words.
 */
@Composable
fun ConsistencyChip(week: WeekCount, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cd = if (week.lastWeek) {
        pluralStringResource(R.plurals.consistency_last_week_cd, week.of, week.logged, week.of)
    } else {
        pluralStringResource(R.plurals.consistency_this_week_cd, week.of, week.logged, week.of)
    }
    val open = stringResource(R.string.consistency_open)
    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.clearAndSetSemantics {
            contentDescription = cd
            role = Role.Button
            onClick(open) {
                onClick()
                true
            }
        }.minimumInteractiveComponentSize().clip(ChipShape)
            .clickable(onClickLabel = open, role = Role.Button, onClick = onClick).heightIn(min = 32.dp),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.EventAvailable,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                consistencyText(week),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

/** FR-E61: what counts as a logged day, the 8-week bars (FR-E62) and „גם „לא אכלתי“ ו„בערך“ נחשבים“. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsistencySheet(bars: List<WeekBar>, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.consistency_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.consistency_what_counts), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.consistency_also_counts), style = MaterialTheme.typography.bodyMedium)
            ConsistencyBars(bars, Modifier.padding(top = 8.dp))
        }
    }
}
