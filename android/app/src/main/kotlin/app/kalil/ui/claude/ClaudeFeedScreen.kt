package app.kalil.ui.claude

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.NutritionItem
import app.kalil.core.model.MessageType
import app.kalil.ui.components.ClaudeCard
import app.kalil.ui.components.ClaudeCardBody
import app.kalil.ui.components.DiffRow
import app.kalil.ui.components.EmptyState
import app.kalil.ui.components.Feedback
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.ProgressRow
import app.kalil.ui.components.ProposalCard
import app.kalil.ui.components.byContent
import app.kalil.ui.components.ltr
import app.kalil.ui.components.typedDecimal
import app.kalil.ui.navigation.ProvideNavScope
import app.kalil.ui.navigation.SharedKeys
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.KalilTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ClaudeFeedRoute(
    onOpenCoach: () -> Unit = {},
    onSetUp: () -> Unit = {},
    viewModel: ClaudeFeedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(Unit) {
        viewModel.messages.collect {
            snackbar.showSnackbar(
                resources.getString(
                    when (it) {
                        FeedMessage.APPLIED -> R.string.feed_applied
                        FeedMessage.INVALID -> R.string.feed_invalid
                        FeedMessage.ENTRY_GONE -> R.string.feed_gone
                        FeedMessage.CLOSED -> R.string.feed_closed
                        FeedMessage.STALE -> R.string.feed_stale
                    },
                ),
            )
        }
    }
    // Whatever is on screen counts as seen: it won't be notified later.
    LaunchedEffect(state.pinned, state.days) {
        val ids = state.pinned.map { it.id } + state.days.flatMap { d -> d.items.map { it.id } }
        if (ids.isNotEmpty()) viewModel.seen(ids)
    }
    ClaudeFeedScreen(
        state,
        FeedActions(
            onFilter = viewModel::setFilter,
            onAccept = viewModel::accept,
            onDismiss = { viewModel.dismiss(it) },
            onReply = viewModel::reply,
            onFeedback = { id, f -> viewModel.feedback(id, f) },
            onOpenCoach = onOpenCoach,
            onSetUp = onSetUp,
            onRefresh = viewModel::refresh,
        ),
        snackbar,
    )
}

/** Everything the owner can do in the feed (keeps the screen signature small). */
class FeedActions(
    val onFilter: (FeedFilter) -> Unit = {},
    val onAccept: (id: String, edited: NutritionItem?) -> Unit = { _, _ -> },
    val onDismiss: (String) -> Unit = {},
    val onReply: (id: String, text: String) -> Unit = { _, _ -> },
    val onFeedback: (String, Feedback) -> Unit = { _, _ -> },
    val onOpenCoach: () -> Unit = {},
    /** Not connected yet → Settings › Claude (FR-E06/E10). */
    val onSetUp: () -> Unit = {},
    /** DR-35: pull-to-refresh → a pull from the data repo. */
    val onRefresh: () -> Unit = {},
)

/** Claude Feed (ux-flows §6): header, filters, pinned proposals, cards grouped by day. */
@Composable
fun ClaudeFeedScreen(
    state: ClaudeFeedUiState,
    actions: FeedActions,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var editing by remember { mutableStateOf<FeedItem?>(null) }
    // US-D5 #1 / DR-34: the open message (card → detail, shared element); back returns to the feed.
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = openId?.let { id -> state.days.flatMap { it.items }.firstOrNull { it.id == id } }?.id
    BackHandler(enabled = open != null) { openId = null }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            Header(state, actions.onOpenCoach, actions.onSetUp)
            if (!state.syncConfigured) {
                Filters(state.filter, actions.onFilter)
                // P6 / U-D-04: a setup card with a button, never a sentence pointing at Settings.
                app.kalil.ui.components.NoticeBanner(
                    stringResource(R.string.feed_not_set_up),
                    stringResource(R.string.feed_how_to_connect),
                    onAction = actions.onSetUp,
                )
                // 013 review DS-4: the empty feed still says what lands here (THINKING, E1); the banner's link is
                // the only action.
                EmptyState(
                    title = stringResource(R.string.feed_empty_title),
                    body = stringResource(R.string.feed_not_connected_body),
                    modifier = Modifier.weight(1f).testTag(FEED_NOT_CONNECTED_TAG),
                    bubble = app.kalil.ui.components.BubbleKind.THINKING,
                )
            } else {
                AnimatedContent(targetState = open, label = "claude-detail", modifier = Modifier.weight(1f)) { id ->
                    ProvideNavScope {
                        val item = id?.let { i -> state.days.flatMap { it.items }.firstOrNull { it.id == i } }
                        if (item == null) {
                            Column {
                                Filters(state.filter, actions.onFilter)
                                Feed(state, actions, onOpen = { openId = it }) { editing = it }
                            }
                        } else {
                            MessageDetail(item, actions) { openId = null }
                        }
                    }
                }
            }
            SnackbarHost(snackbar)
        }
    }
    editing?.let { item ->
        EditProposalDialog(item.proposal!!.item, onDismiss = { editing = null }) {
            actions.onAccept(item.id, it)
            editing = null
        }
    }
}

@Composable
private fun Header(state: ClaudeFeedUiState, onOpenCoach: () -> Unit, onSetUp: () -> Unit = {}) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                stringResource(R.string.nav_claude),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            // "Ask Claude" opens the Claude app (T355, D-52).
            androidx.compose.material3.FilledTonalButton(
                onClick = onOpenCoach,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.coach_open))
            }
        }
        // Nothing half-set-up looks "working" (P6): no "next review" until Claude is connected.
        if (state.syncConfigured) {
            val next = ltr(state.nextRun.orEmpty())
            Text(
                state.lastRunAt?.let { stringResource(R.string.feed_last_review, ltr(hhmm(it)), next) }
                    ?: stringResource(R.string.feed_no_review_yet, next),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.reviewLate) {
            Text(
                stringResource(R.string.feed_review_late),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        state.syncError?.let {
            // P3: the message and the fix as a button (Settings › Claude), not text alone (review M7).
            app.kalil.ui.components.NoticeBanner(
                stringResource(app.kalil.sync.syncErrorText(it)),
                stringResource(R.string.action_fix),
                onAction = onSetUp,
            )
        }
    }
}

@Composable
private fun Filters(selected: FeedFilter, onFilter: (FeedFilter) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(FeedFilter.entries) { f ->
            FilterChip(
                selected = f == selected,
                onClick = { onFilter(f) },
                label = {
                    Text(
                        stringResource(
                            when (f) {
                                FeedFilter.ALL -> R.string.feed_filter_all
                                FeedFilter.CORRECTIONS -> R.string.feed_filter_corrections
                                FeedFilter.SUMMARIES -> R.string.feed_filter_summaries
                                FeedFilter.INSIGHTS -> R.string.feed_filter_insights
                            },
                        ),
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Feed(state: ClaudeFeedUiState, actions: FeedActions, onOpen: (String) -> Unit, onEdit: (FeedItem) -> Unit) {
    val refreshLabel = stringResource(R.string.feed_refresh)
    // DR-35: pull down → a pull from the data repo; TalkBack gets the same as an action (P8: two ways).
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = actions.onRefresh,
        modifier = Modifier.fillMaxSize().semantics {
            customActions = listOf(
                CustomAccessibilityAction(refreshLabel) {
                    actions.onRefresh()
                    true
                },
            )
        },
    ) {
        FeedList(state, actions, onOpen, onEdit)
    }
}

@Composable
private fun FeedList(
    state: ClaudeFeedUiState,
    actions: FeedActions,
    onOpen: (String) -> Unit,
    onEdit: (FeedItem) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        state.focus?.let { focus -> item(key = "focus") { FocusCard(focus) } }
        if (state.pinned.isEmpty() && state.days.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title = stringResource(R.string.feed_empty_title),
                    body = stringResource(R.string.feed_empty_body),
                    modifier = Modifier.fillParentMaxHeight(if (state.focus == null) 1f else EMPTY_UNDER_FOCUS),
                    bubble = app.kalil.ui.components.BubbleKind.THINKING, // 013 A-18 (E1)
                )
            }
        }
        items(state.pinned, key = { "p" + it.id }) { item ->
            ProposalCard(
                title = item.title,
                rows = item.proposal!!.rows,
                reason = item.body,
                onAccept = { actions.onAccept(item.id, null) },
                onEdit = { onEdit(item) },
                onDismiss = { actions.onDismiss(item.id) },
            )
        }
        state.days.forEach { day ->
            item(key = "d" + day.day) {
                Text(
                    dayLabel(day.day, state.today),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
            }
            items(day.items, key = { it.id }) { item -> FeedCard(item, actions, onOpen) }
        }
    }
}

/** DR-03: "Claude's current focus" — the coach notes Claude keeps, first lines with Show more / Show less. */
@Composable
private fun FocusCard(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag(FOCUS_TAG),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.feed_focus_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge.byContent(), // Claude writes in either language
                maxLines = if (expanded) Int.MAX_VALUE else FOCUS_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
            )
            if (expanded || overflows) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (expanded) R.string.feed_focus_less else R.string.feed_focus_more))
                }
            }
        }
    }
}

/** US-D5 #1: one message on its own; the card travels here from the feed (shared element). */
@Composable
private fun MessageDetail(item: FeedItem, actions: FeedActions, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            Text(stringResource(R.string.feed_back_to_feed), modifier = Modifier.padding(start = 8.dp))
        }
        FeedCard(item, actions, onOpen = null)
    }
}

@Composable
private fun FeedCard(item: FeedItem, actions: FeedActions, onOpen: ((String) -> Unit)?) {
    var replying by rememberSaveable(item.id) { mutableStateOf(false) }
    var text by rememberSaveable(item.id) { mutableStateOf("") }
    val openLabel = stringResource(R.string.feed_open_message)
    val shared = Modifier.kalilShared(SharedKeys.claude(item.id))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ClaudeCard(
            modifier = if (onOpen == null) shared else shared.clickable(onClickLabel = openLabel) { onOpen(item.id) },
            title = item.title,
            body = item.body,
            time = ltr(item.time),
            card = item.card,
            quickReplies = if (item.reply == null) item.quickReplies else emptyList(),
            onQuickReply = { actions.onReply(item.id, it) },
            feedback = item.feedback,
            onFeedback = { actions.onFeedback(item.id, it) },
        )
        if (item.reply != null) {
            Text(
                stringResource(R.string.feed_you_replied, item.reply),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        } else if (replying) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_REPLY) },
                    label = { Text(stringResource(R.string.feed_reply_hint)) },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        actions.onReply(item.id, text)
                        replying = false
                    },
                    enabled = text.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.feed_send)) }
            }
        } else {
            TextButton(onClick = { replying = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.feed_reply))
            }
        }
    }
}

/** 010 FR-L53 (K-31): the edited correction — a decimal comma reads as a point (1.8.0 dropped it: „1,5“ → 15). */
internal fun proposalOf(
    name: String,
    grams: String,
    kcal: String,
    protein: String,
    carbs: String,
    fat: String,
): NutritionItem? {
    fun String.num() = typedDecimal(this).toDoubleOrNull()?.takeIf { it.isFinite() }
    return kcal.num()?.let { k ->
        NutritionItem(
            name.trim(),
            grams.num(),
            k,
            protein.num() ?: 0.0,
            carbs.num() ?: 0.0,
            fat.num() ?: 0.0,
            confidence = null,
        )
    }?.takeIf { it.name.isNotBlank() }
}

@Composable
private fun EditProposalDialog(item: NutritionItem, onDismiss: () -> Unit, onSave: (NutritionItem) -> Unit) {
    var name by remember { mutableStateOf(item.name) }
    var grams by remember { mutableStateOf(item.grams?.let(::num).orEmpty()) }
    var kcal by remember { mutableStateOf(num(item.kcal)) }
    var protein by remember { mutableStateOf(num(item.proteinG)) }
    var carbs by remember { mutableStateOf(num(item.carbsG)) }
    var fat by remember { mutableStateOf(num(item.fatG)) }
    val parsed = proposalOf(name, grams, kcal, protein, carbs, fat)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.feed_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, {
                    name = it
                }, label = { Text(stringResource(R.string.manual_name)) }, singleLine = true)
                NumberField(grams, { grams = it }, R.string.manual_grams)
                NumberField(kcal, { kcal = it }, R.string.manual_kcal)
                NumberField(protein, { protein = it }, R.string.manual_protein)
                NumberField(carbs, { carbs = it }, R.string.manual_carbs)
                NumberField(fat, { fat = it }, R.string.manual_fat)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                parsed?.let(onSave)
            }, enabled = parsed != null) { Text(stringResource(R.string.action_accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: Int) {
    OutlinedTextField(
        value,
        { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) }, // 010 FR-L53: „1,5“ is 1.5
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

private const val MAX_REPLY = 500
private const val FOCUS_LINES = 4
private const val EMPTY_UNDER_FOCUS = 0.6f

/** Test tag of the "Claude's current focus" card (DR-03). */
const val FOCUS_TAG = "claude_focus"

private fun num(d: Double) = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

@Composable
private fun hhmm(millis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
}

@Composable
private fun dayLabel(day: LocalDate, today: LocalDate?): String {
    return when (day) {
        today -> stringResource(R.string.feed_today)
        today?.minusDays(1) -> stringResource(R.string.feed_yesterday)
        else -> day.format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]),
        )
    }
}

/** Fixed sample for previews and screenshot tests. */
object FeedSamples {
    private fun item(
        id: String,
        type: MessageType,
        title: String,
        body: String,
        time: String,
        card: ClaudeCardBody? = null,
    ) =
        FeedItem(id, type, title, body, time, card, emptyList(), null, null, null)

    val full = ClaudeFeedUiState(
        today = LocalDate.of(2026, 11, 7),
        lastRunAt = null,
        nextRun = "15:00",
        syncConfigured = true,
        focus = "Focus this week: protein at breakfast.\n• Eggs or yogurt first thing\n• Water before lunch",
        pinned = listOf(
            item(
                "c",
                MessageType.CORRECTION,
                "Lunch looks a bit oilier",
                "The rice looks stir-fried. ~1 tbsp oil.",
                "14:05",
            )
                .copy(
                    proposal = FeedProposal(
                        listOf(DiffRow("Lunch", "640", "760")),
                        NutritionItem("Oil (estimate)", 14.0, 120.0, 0.0, 0.0, 14.0, null),
                    ),
                ),
        ),
        days = listOf(
            FeedDay(
                LocalDate.of(2026, 11, 7),
                listOf(
                    item(
                        "w",
                        MessageType.NUDGE,
                        "Glass of water now",
                        "You're about 600 ml behind for 15:00.",
                        "15:05",
                        ClaudeCardBody.Progress(listOf(ProgressRow("Water", 900f, 2500f, "900 / 2500"))),
                    ).copy(quickReplies = listOf("Done", "Later"), feedback = Feedback.UP),
                    item(
                        "s",
                        MessageType.SUMMARY,
                        "Today in short",
                        "Win: protein. Tomorrow: water before lunch.",
                        "23:00",
                        ClaudeCardBody.Table(
                            emptyList(),
                            listOf(listOf("Calories", "1820", "1950"), listOf("Protein g", "122", "120")),
                        ),
                    ).copy(reply = "Thanks!"),
                    item(
                        "i",
                        MessageType.INSIGHT,
                        "Afternoon snacks",
                        "4 of the last 7 days: a snack at 16:00–17:00.",
                        "20:05",
                        ClaudeCardBody.Checklist(
                            listOf("Add protein to lunch" to false, "Fruit ready at 16:00" to true),
                        ),
                    ),
                ),
            ),
        ),
    )
}

@KalilPreviews
@Composable
private fun ClaudeFeedPreview() = KalilTheme { ClaudeFeedScreen(FeedSamples.full, FeedActions()) }

/** DS-4: the not-connected empty feed. */
const val FEED_NOT_CONNECTED_TAG = "feed_not_connected"
