package app.kalil.ui.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.ai.ChatTurn
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.byContent
import app.kalil.ui.components.markdownLite
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

@Composable
fun CoachRoute(
    onBack: () -> Unit,
    onSetUp: () -> Unit = {},
    viewModel: CoachViewModel = hiltViewModel(),
    ready: app.kalil.ui.settings.PhotoReadyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyReady by ready.ready.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0].language.let { if (it == "iw" || it == "he") "he" else "en" }
    CoachScreen(state, onBack, needsSetup = keyReady == false, onSetUp = onSetUp) { viewModel.send(it, language) }
}

/** Coach (T089, US7 #2, #4): Claude's current notes on top, then a short chat. Suggestions only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachScreen(
    state: CoachUiState,
    onBack: () -> Unit,
    needsSetup: Boolean = false,
    onSetUp: () -> Unit = {},
    onSend: (String) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    // Follow new answers and errors (review L7).
    LaunchedEffect(state.turns.size, state.error) {
        if (state.turns.isNotEmpty() ||
            state.error != null
        ) {
            list.animateScrollToItem(list.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.coach_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            LazyColumn(
                state = list,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // U-S-08: no key → say so before he types, with the button that fixes it.
                if (needsSetup) {
                    item {
                        app.kalil.ui.components.NoticeBanner(
                            stringResource(R.string.coach_error_key),
                            stringResource(R.string.action_set_up_now),
                            onAction = onSetUp,
                        )
                    }
                }
                item { NotesCard(state.notes) }
                items(state.turns) { Bubble(it) }
                if (state.sending) {
                    item {
                        val busy = stringResource(R.string.coach_thinking)
                        LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = busy })
                    }
                }
                state.error?.let { item { ErrorText(it) } }
            }
            if (state.turns.isEmpty()) {
                val prompts = listOf(
                    R.string.coach_suggest_dinner,
                    R.string.coach_suggest_week,
                    R.string.coach_suggest_snack,
                )
                    .map { stringResource(it) }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(prompts) { p -> AssistChip(onClick = { onSend(p) }, label = { Text(p) }) }
                }
            }
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_DRAFT) },
                    label = { Text(stringResource(R.string.coach_ask)) },
                    modifier = Modifier.weight(1f),
                    maxLines = 4,
                )
                IconButton(
                    onClick = {
                        onSend(draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank() && !state.sending && !needsSetup,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Icon(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.coach_send)) }
            }
        }
    }
}

@Composable
private fun NotesCard(notes: String?) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.coach_notes_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                notes?.let { markdownLite(it) }
                    ?: androidx.compose.ui.text.AnnotatedString(stringResource(R.string.coach_notes_empty)),
                style = MaterialTheme.typography.bodyMedium.byContent(),
            )
            Text(
                stringResource(R.string.coach_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Bubble(turn: ChatTurn) {
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (turn.fromOwner) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            shape = CardShape,
            color = if (turn.fromOwner) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ) {
            Text(
                if (turn.fromOwner) androidx.compose.ui.text.AnnotatedString(turn.text) else markdownLite(turn.text),
                style = MaterialTheme.typography.bodyLarge.byContent(),
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun ErrorText(e: CoachError) = Text(
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    text =
        stringResource(
            when (e) {
                CoachError.NO_KEY -> R.string.coach_error_key
                CoachError.AI_OFF -> R.string.coach_error_off
                CoachError.UNAVAILABLE -> R.string.coach_error_unavailable
                CoachError.LIMIT -> R.string.coach_error_limit
                CoachError.NO_PROFILE -> R.string.coach_error_profile
            },
        ),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.error,
)

private const val MAX_DRAFT = 1000

@KalilPreviews
@Composable
private fun CoachPreview() = KalilTheme {
    CoachScreen(CoachSamples.chat, {}, onSend = {})
}

object CoachSamples {
    val chat = CoachUiState(
        notes = "**Focus this week:** protein at breakfast — eggs or yogurt.",
        turns = listOf(
            ChatTurn(true, "What should I eat for dinner?"),
            ChatTurn(
                false,
                "You have about **820 kcal** left. Grilled chicken, a big salad and rice (150 g) fits well.",
            ),
        ),
    )
}
