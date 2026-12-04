package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.navigation.SettingsSection
import app.kalil.ui.theme.CardShape

/**
 * 011 T611 (FR-H03, ux §2.4): one row of the status sheet — a 1.8 banner that is not about data safety, with the
 * banner's own copy and action. [content] gets `close`, called before an action that leaves home.
 */
class StatusItem(val key: String, val content: @Composable (close: () -> Unit) -> Unit)

/** „2 דברים לראות ›“ — shown only when there is something; it counts the sheet's rows. */
@Composable
fun StatusLine(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onOpen,
        shape = CardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth().testTag(STATUS_LINE_TAG).semantics { role = Role.Button },
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                pluralStringResource(R.plurals.status_line, count, count),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/** The rows; the sheet closes itself when the last one is answered. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusSheet(items: List<StatusItem>, onDismiss: () -> Unit) {
    LaunchedEffect(items.isEmpty()) { if (items.isEmpty()) onDismiss() }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(STATUS_SHEET_TAG)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.status_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            items.forEach { item -> item.content(onDismiss) }
        }
    }
}

const val STATUS_LINE_TAG = "status_line"
const val STATUS_SHEET_TAG = "status_sheet"

/** What the status sheet is built from (the 1.8 banners' conditions, unchanged). */
class StatusInputs(
    val state: TodayUiState,
    val remindersBlocked: Boolean,
    val remindersLimited: Boolean,
    val restoreHeld: Boolean,
    val mealMove: app.kalil.core.reminders.MoveSuggestion?,
    val newStory: String?,
    val spotlight: app.kalil.core.layout.Spotlight?,
)

class StatusActions(
    val onOpenSection: (app.kalil.ui.navigation.SettingsSection) -> Unit,
    val onKeysPrompt: () -> Unit,
    val onMealMove: (Boolean) -> Unit,
    val onOpenStory: (String) -> Unit,
    val spotlight: @Composable (app.kalil.core.layout.Spotlight) -> Unit,
)

/**
 * ux §2.4: each row is the 1.8 banner — the same sentence and the same action. An action that leaves home closes
 * the sheet first, so coming back never finds it open over home.
 */
fun statusItems(input: StatusInputs, actions: StatusActions): List<StatusItem> {
    val s = input.state

    // A Fix row: the 1.8 banner's sentence and action; the action closes the sheet, then opens Settings.
    fun fix(key: String, text: Int, action: Int, target: SettingsSection, before: () -> Unit = {}) =
        StatusItem(key) { close ->
            app.kalil.ui.components.NoticeBanner(
                stringResource(text),
                stringResource(action),
                Modifier.padding(horizontal = 16.dp),
            ) {
                before()
                close()
                actions.onOpenSection(target)
            }
        }
    return buildList {
        // NEW-01 (T449, B20): an unfinished restore never applies by itself over newer data; he chooses.
        if (input.restoreHeld) {
            add(
                fix("restore", R.string.restore_held_banner, R.string.restore_held_action, SettingsSection.BACKUP),
            )
        }
        // Re-audit A-04: reminders that can't arrive are said out loud, with the fix.
        if (input.remindersBlocked || input.remindersLimited) {
            val text =
                if (input.remindersLimited) R.string.reminders_limited_banner else R.string.reminders_blocked_banner
            add(fix("reminders", text, R.string.action_fix, SettingsSection.REMINDERS))
        }
        if (s.syncTokenRejected) {
            add(
                fix("sync", R.string.sync_token_banner, R.string.action_fix, SettingsSection.CLAUDE),
            )
        }
        // Re-audit R-05 / D-52: a restored Claude connection needs its GitHub key again — say so.
        if (s.keysPrompt && s.claudeRepoRestored) {
            add(
                fix(
                    "keys",
                    R.string.keys_prompt_both,
                    R.string.keys_prompt_action,
                    SettingsSection.CLAUDE,
                    actions.onKeysPrompt,
                ),
            )
        }
        // T418 „להזיז?“ (today only); answering removes the row.
        input.mealMove?.takeIf { s.dayOffset == 0 }?.let { move ->
            add(StatusItem("meal-move") { MealMoveCard(move, actions.onMealMove) })
        }
        // Monday's story.
        input.newStory?.let { id -> add(storyItem(id, actions)) }
        input.spotlight?.let { spot -> add(StatusItem("spotlight") { actions.spotlight(spot) }) }
    }
}

private fun storyItem(id: String, actions: StatusActions) = StatusItem("story") { close ->
    app.kalil.ui.components.NextActionCard(
        text = stringResource(R.string.story_new),
        actionLabel = stringResource(R.string.story_open),
        onAction = {
            close()
            actions.onOpenStory(id)
        },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}
