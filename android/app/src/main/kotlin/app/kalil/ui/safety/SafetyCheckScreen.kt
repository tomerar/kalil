package app.kalil.ui.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.target.Mode
import app.kalil.core.target.ProfileSnapshot
import app.kalil.core.target.SafetyAnswer
import app.kalil.core.target.SafetyOffer
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.formatPace
import app.kalil.ui.components.isolate
import app.kalil.ui.theme.CardShape

/** What the check's buttons do (the screen itself holds no state — SC-C4). */
class SafetyActions(
    val onToggle: (SafetyAnswer) -> Unit = {},
    val onNone: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onAccept: (SafetyOffer.Change, Boolean) -> Unit = { _, _ -> },
    val onApply: () -> Unit = {},
    val onDecline: () -> Unit = {},
    val onUndo: () -> Unit = {},
    val onContinue: () -> Unit = {},
)

/**
 * 013 FR-C03 (A-5): the check as a route. [onBack] non-null = opened from Settings or the home card (a top bar with
 * Back); null = the onboarding step (inside the step frame). Its own view model, no saved state: a process death
 * starts it over with nothing remembered.
 */
@Composable
fun SafetyCheckRoute(
    onDone: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: SafetyCheckViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latestDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel) { viewModel.done.collect { latestDone() } }
    LaunchedEffect(Unit) { viewModel.restartIfFinished() }
    androidx.activity.compose.BackHandler(enabled = state.stage != SafetyStage.QUESTION) { viewModel.back() }
    SafetyCheckScreen(
        state,
        SafetyActions(
            onToggle = viewModel::toggle,
            onNone = viewModel::none,
            onNext = { viewModel.next() },
            onAccept = viewModel::accept,
            onApply = { viewModel.apply() },
            onDecline = { viewModel.decline() },
            onUndo = { viewModel.undo() },
            onContinue = { viewModel.continueAfterApply() },
        ),
        onBack = onBack?.let { back -> { if (!viewModel.back()) back() } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyCheckScreen(state: SafetyUiState, actions: SafetyActions, onBack: (() -> Unit)? = null) {
    // A-36: a plain health screen — no bubble here.
    // R-9: no Recents snapshot or screenshot while an answer can be on screen.
    app.kalil.ui.components.SecureWindow()
    Scaffold(
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                        }
                    },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        // The onboarding frame already sits inside the system bars.
        contentWindowInsets = if (onBack == null) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
    ) { padding ->
        if (state.finished) return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp).testTag(SAFETY_TAG),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.stage) {
                SafetyStage.QUESTION -> Question(state, actions)
                SafetyStage.RESULT -> Result(state, actions)
                SafetyStage.APPLIED -> Applied(state, actions)
            }
        }
    }
}

@Composable
private fun Title() = Text(
    stringResource(R.string.safety_check_title),
    style = MaterialTheme.typography.headlineSmall,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun ColumnScope.Question(state: SafetyUiState, actions: SafetyActions) {
    Title()
    Text(stringResource(R.string.safety_q), style = MaterialTheme.typography.titleMedium)
    Column {
        SafetyAnswer.entries.forEach { a ->
            CheckRow(stringResource(label(a)), a in state.answers) { actions.onToggle(a) }
        }
        CheckRow(stringResource(R.string.safety_none), state.answers.isEmpty()) { actions.onNone() }
    }
    Text(
        stringResource(R.string.safety_private),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(
        onClick = actions.onNext,
        enabled = !state.busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) { Text(stringResource(R.string.safety_continue)) }
}

@Composable
private fun ColumnScope.Result(state: SafetyUiState, actions: SafetyActions) {
    Title()
    SafetyAnswer.entries.filter { it in state.answers }.forEach { a ->
        val offer = state.offers.filterIsInstance<SafetyOffer.Change>().firstOrNull { offerOf(it) == a }
        Explanation(stringResource(label(a)), stringResource(body(a)), offer, state, actions)
    }
    state.offers.filterIsInstance<SafetyOffer.BackToLoss>().firstOrNull()?.let {
        Explanation(null, null, it, state, actions)
    }
    val before = state.before
    val after = state.after
    if (before != null && after != null && after != before) Changes(before, after)
    if (state.failed) Failed()
    Button(
        onClick = actions.onApply,
        enabled = !state.busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) { Text(stringResource(R.string.safety_continue)) }
    if (state.offers.any { it is SafetyOffer.Change }) {
        TextButton(
            onClick = actions.onDecline,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.safety_decline)) }
    }
}

@Composable
private fun ColumnScope.Applied(state: SafetyUiState, actions: SafetyActions) {
    Text(
        stringResource(R.string.safety_applied_title), // DS-13: what changed, not "saved" after "nothing is saved"
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.semantics {
            heading()
            liveRegion = LiveRegionMode.Polite
        },
    )
    val before = state.before
    val after = state.after
    if (before != null && after != null) Changes(before, after)
    if (state.failed) Failed()
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = actions.onUndo, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.action_undo))
        }
        Button(onClick = actions.onContinue, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.safety_continue))
        }
    }
}

/** R-14: an apply or undo could not be written — calm words, read once by TalkBack; the buttons work again. */
@Composable
private fun Failed() = Text(
    stringResource(R.string.safety_failed),
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.testTag(SAFETY_FAILED_TAG).semantics { liveRegion = LiveRegionMode.Polite },
)

/** One answer: its words, and the offer (unchecked — D-102: an offer he confirms, never a default). */
@Composable
private fun Explanation(
    title: String?,
    body: String?,
    offer: SafetyOffer.Change?,
    state: SafetyUiState,
    actions: SafetyActions,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            body?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (offer != null) {
                CheckRow(offerText(offer), offer in state.accepted) {
                    actions.onAccept(offer, offer !in state.accepted)
                }
            }
        }
    }
}

/** Before → after, for each value the accepted offers change (A-2). */
@Composable
private fun Changes(before: ProfileSnapshot, after: ProfileSnapshot) {
    Column(
        Modifier.fillMaxWidth().testTag(SAFETY_CHANGES_TAG),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val style = MaterialTheme.typography.bodyLarge
        if (before.mode != after.mode) {
            val text = if (after.mode ==
                Mode.MAINTENANCE
            ) {
                R.string.safety_pregnant_offer
            } else {
                R.string.safety_back_to_loss
            }
            Text(stringResource(text), style = style)
        }
        // R-2: the pregnancy offer turns his own target off too (a manual target always wins) — say it.
        val manual = before.manualTargetKcal
        if (manual != null && after.manualTargetKcal == null) {
            Text(stringResource(R.string.safety_manual_off, isolate(formatNumber(manual))), style = style)
        }
        // DS-13: one row format, "label: before → after", each change kept on one line.
        if (before.paceKgPerWeek != after.paceKgPerWeek) {
            Text(
                stringResource(R.string.safety_row_pace, change(pace(before.paceKgPerWeek), pace(after.paceKgPerWeek))),
                style = style,
            )
        }
        if (before.floorKcal != after.floorKcal) {
            Text(
                stringResource(
                    R.string.safety_row_floor,
                    change(formatNumber(before.floorKcal), formatNumber(after.floorKcal)),
                ),
                style = style,
            )
        }
        if (before.proteinG != after.proteinG) {
            Text(
                stringResource(
                    R.string.safety_row_protein,
                    change(formatNumber(before.proteinG), formatNumber(after.proteinG)),
                ),
                style = style,
            )
        }
    }
}

/** „a ← b“ as one unbreakable run (no-break spaces around the arrow). */
@Composable
private fun change(from: String, to: String): String =
    stringResource(R.string.proposal_from_to, from, to).replace(' ', '\u00A0')

/** A 56 dp checkbox row; the whole row toggles and TalkBack reads it as one checkbox. */
@Composable
private fun CheckRow(text: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun offerText(offer: SafetyOffer.Change): String = when (offer) {
    SafetyOffer.ToMaintenance -> stringResource(R.string.safety_pregnant_offer)
    is SafetyOffer.CapPace -> stringResource(R.string.safety_bf_offer)
    is SafetyOffer.Protein -> stringResource(R.string.safety_kidney_offer, formatNumber(offer.grams))
    SafetyOffer.BackToLoss -> stringResource(R.string.safety_back_to_loss)
}

@Composable
private fun pace(kg: Double): String = isolate(formatPace(kg))

private fun offerOf(offer: SafetyOffer.Change): SafetyAnswer? = when (offer) {
    SafetyOffer.ToMaintenance -> SafetyAnswer.PREGNANT
    is SafetyOffer.CapPace -> SafetyAnswer.BREASTFEEDING
    is SafetyOffer.Protein -> SafetyAnswer.KIDNEY
    SafetyOffer.BackToLoss -> null
}

private fun label(a: SafetyAnswer): Int = when (a) {
    SafetyAnswer.PREGNANT -> R.string.safety_pregnant
    SafetyAnswer.BREASTFEEDING -> R.string.safety_breastfeeding
    SafetyAnswer.EATING_DISORDER -> R.string.safety_ed
    SafetyAnswer.LOW_SUGAR_MEDICINE -> R.string.safety_insulin
    SafetyAnswer.KIDNEY -> R.string.safety_kidney
}

private fun body(a: SafetyAnswer): Int = when (a) {
    SafetyAnswer.PREGNANT -> R.string.safety_pregnant_body
    SafetyAnswer.BREASTFEEDING -> R.string.safety_bf_body
    SafetyAnswer.EATING_DISORDER -> R.string.safety_ed_body
    SafetyAnswer.LOW_SUGAR_MEDICINE -> R.string.safety_insulin_body
    SafetyAnswer.KIDNEY -> R.string.safety_kidney_body
}

/**
 * 013 FR-C03 (A-32, A-36): the one-time home card for people who had Kalil before 1.9.3. A tap opens the check; ✕
 * puts it away for good on this phone. No bubble, no number.
 */
@Composable
fun SafetyCard(onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onOpen,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag(SAFETY_CARD_TAG),
    ) {
        Column(Modifier.padding(start = 16.dp, bottom = 12.dp, end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.safety_card),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(top = 12.dp),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.action_dismiss), Modifier.size(20.dp))
                }
            }
            // DS-7: a visible way in (tonal — Today has no filled primary, C5).
            FilledTonalButton(
                onClick = onOpen,
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp).testTag(SAFETY_CARD_START_TAG),
            ) { Text(stringResource(R.string.safety_card_start)) }
        }
    }
}

const val SAFETY_TAG = "safety_check"
const val SAFETY_CHANGES_TAG = "safety_changes"
const val SAFETY_CARD_TAG = "safety_card"
const val SAFETY_CARD_START_TAG = "safety_card_start"
const val SAFETY_FAILED_TAG = "safety_failed"
