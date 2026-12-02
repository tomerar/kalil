package app.kalil.ui.today

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.day.Lapse
import app.kalil.core.today.NextAction
import app.kalil.ui.components.NextActionCard

/** 008 FR-E71: the words of each kind line (A-13: line C never names the day). */
fun lapseText(lapse: Lapse): Int = when (lapse) {
    Lapse.MISSED -> R.string.lapse_missed
    Lapse.BACK -> R.string.lapse_back
    Lapse.CALM -> R.string.lapse_calm
}

/**
 * 008 FR-E50: the Today hero for yesterday — „אתמול חסרים: ערב · 2 תמונות“, „להשלים“ (the sheet for yesterday) and ⋮
 * „לא עכשיו“ (hides it for this morning). The morning's kind line (FR-E70) sits under the words.
 */
@Composable
fun YesterdayCard(
    card: NextAction.Yesterday,
    lapse: Lapse?,
    onComplete: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photos = card.photos.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.next_yesterday_photos, it, it) }
    val text = if (card.open.isEmpty()) {
        stringResource(
            R.string.next_yesterday_waiting,
            pluralStringResource(R.plurals.close_day_photos, card.photos, card.photos),
        )
    } else {
        val open = card.open.map { stringResource(slotName(it)) }.joinToString(", ")
        listOfNotNull(stringResource(R.string.next_yesterday_open, open), photos).joinToString(" · ")
    }
    NextActionCard(
        text,
        stringResource(R.string.next_yesterday_action),
        onComplete,
        modifier,
        line = lapse?.let { stringResource(lapseText(it)) },
        trailing = { LaterMenu(onLater) },
    )
}

@Composable
private fun LaterMenu(onLater: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Rounded.MoreVert, stringResource(R.string.next_yesterday_more_cd))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.morning_not_now)) },
            onClick = {
                open = false
                onLater()
            },
        )
    }
}

/** 008 FR-E70: the kind line as its own one-line card when the yesterday card isn't due; ✕ puts it away for today. */
@Composable
fun LapseCard(lapse: Lapse, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(lapseText(lapse)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, stringResource(R.string.lapse_dismiss_cd), Modifier.size(20.dp))
            }
        }
    }
}
