package app.kalil.ui.claude

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.claude.AcceptResult
import app.kalil.claude.ClaudeActions
import app.kalil.claude.ProposedChange
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.roundKcal
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MessageFeedback
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType
import app.kalil.core.sync.SyncWindow
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.components.ClaudeCardBody
import app.kalil.ui.components.DiffRow
import app.kalil.ui.components.Feedback
import app.kalil.ui.components.ProgressRow
import app.kalil.work.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

enum class FeedFilter { ALL, CORRECTIONS, SUMMARIES, INSIGHTS }

@Immutable
data class FeedProposal(val rows: List<DiffRow>, val item: NutritionItem)

@Immutable
data class FeedItem(
    val id: String,
    val type: MessageType,
    val title: String,
    val body: String,
    /** Local delivery time, HH:mm. */
    val time: String,
    val card: ClaudeCardBody?,
    val quickReplies: List<String>,
    val feedback: Feedback?,
    val reply: String?,
    /** Open correction → pinned at top with Accept / Edit / Dismiss. */
    val proposal: FeedProposal?,
    /** 014 T681 (FR-V42): the meal changed after Claude looked — "based on data from" this HH:mm; null = fresh. */
    val staleAt: String? = null,
)

@Immutable
data class FeedDay(val day: LocalDate, val items: List<FeedItem>)

data class ClaudeFeedUiState(
    val filter: FeedFilter = FeedFilter.ALL,
    val pinned: List<FeedItem> = emptyList(),
    val days: List<FeedDay> = emptyList(),
    /** Epoch millis of Claude's last run, null = never. */
    val lastRunAt: Long? = null,
    /** "HH:mm" of the next scheduled run. */
    val nextRun: String? = null,
    val syncConfigured: Boolean = false,
    val syncError: String? = null,
    /** R10: Claude's hourly review hasn't run for over 3 h during the day. */
    val reviewLate: Boolean = false,
    /** The owner's logical today, for the "Today / Yesterday" day headers. */
    val today: LocalDate? = null,
    /** DR-03: Claude's current focus (`memory/coach-notes.md`) as plain text; null = nothing to show. */
    val focus: String? = null,
    /** DR-35: a pull-to-refresh sync is running. */
    val refreshing: Boolean = false,
)

enum class FeedMessage { APPLIED, INVALID, ENTRY_GONE, CLOSED, STALE }

/** Claude Feed (T056, ux-flows §6, FR-084). Reactions go through [ClaudeActions] (outcomes, validation). */
@HiltViewModel
class ClaudeFeedViewModel
    @Inject
    constructor(
        db: KalilDatabase,
        settings: SettingsStore,
        private val actions: ClaudeActions,
        private val clock: DayClock,
        private val sync: SyncScheduler,
        private val notifier: app.kalil.notify.ClaudeNotifier,
    ) : ViewModel() {
        /** Re-evaluates "due" every minute so a message appears at its deliverAt while the feed is open. */
        private val tick = kotlinx.coroutines.flow.flow {
            while (true) {
                emit(Unit)
                kotlinx.coroutines.delay(TICK_MILLIS)
            }
        }
        private val filter = MutableStateFlow(FeedFilter.ALL)
        private val refreshing = MutableStateFlow(false)
        private val settingsFlow = settings.settings
        private val messagesOut = Channel<FeedMessage>(Channel.BUFFERED)
        val messages = messagesOut.receiveAsFlow()

        private val focus = combine(db.coachNoteDao().observeLatest(), refreshing) { note, r ->
            focusText(note?.content) to r
        }

        val state: StateFlow<ClaudeFeedUiState> = combine(
            db.claudeMessageDao().observeAll(),
            settings.settings,
            filter,
            tick,
            focus,
        ) { all, s, f, _, (focusText, isRefreshing) ->
            val now = clock.nowMillis()
            val zone = clock.zone()
            val visible = all.filter { it.deliverAt <= now && it.state != MessageState.EXPIRED && !expired(it, now) }
                .map { toItem(it, zone) }
            val (open, rest) = visible.partition { it.proposal != null }
            // 014 T681 (FR-V42): the stale line — the Accept rule, read again each minute (the tick) and on each change.
            val pinned = open.map { p ->
                val at = all.firstOrNull { it.id == p.id }?.let { actions.staleSince(it) }
                if (at == null) p else p.copy(staleAt = hhmm(at, zone))
            }
            val filtered = rest.filter { f.matches(it.type) }
            val stamp = clock.stamp(now)
            val next = SyncWindow.nextClaudeRunMinute(LogicalDay.minuteOfDay(now, stamp.tzOffsetMin)) % MINUTES_PER_DAY
            ClaudeFeedUiState(
                filter = f,
                pinned = if (f == FeedFilter.ALL || f == FeedFilter.CORRECTIONS) pinned else emptyList(),
                days = filtered.groupBy { dayOf(it, all, zone) }.map { (d, items) ->
                    FeedDay(d, items)
                }.sortedByDescending { it.day },
                lastRunAt = s.lastClaudeRunAt,
                nextRun = "%02d:%02d".format(next / MINUTES_PER_HOUR, next % MINUTES_PER_HOUR),
                syncConfigured = s.dataRepo != null,
                syncError = s.syncError,
                reviewLate = s.dataRepo != null &&
                    SyncWindow.reviewLate(
                        s.lastClaudeRunAt,
                        now,
                        LogicalDay.minuteOfDay(now, stamp.tzOffsetMin),
                        setUpAt = s.lastPushAt,
                    ),
                today = LocalDate.parse(stamp.logicalDay),
                focus = focusText,
                refreshing = isRefreshing,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ClaudeFeedUiState())

        fun setFilter(f: FeedFilter) {
            filter.value = f
        }

        /**
         * DR-35: pull-to-refresh = the app-open pull (fresh messages and coach notes). The spinner stops when the
         * pull is recorded (or fails), or after [REFRESH_TIMEOUT] — offline work waits for the network.
         */
        fun refresh() {
            if (refreshing.value) return
            refreshing.value = true
            viewModelScope.launch {
                try {
                    val before = settingsFlow.first()
                    sync.pullNow()
                    withTimeoutOrNull(REFRESH_TIMEOUT) {
                        settingsFlow.first { it.lastPullAt != before.lastPullAt || it.syncError != before.syncError }
                    }
                } finally {
                    refreshing.value = false
                }
            }
        }

        fun accept(id: String, edited: NutritionItem? = null) = viewModelScope.launch {
            val r = actions.accept(id, edited)
            messagesOut.send(
                when (r) {
                    AcceptResult.APPLIED -> FeedMessage.APPLIED
                    AcceptResult.ENTRY_GONE -> FeedMessage.ENTRY_GONE
                    AcceptResult.INVALID, AcceptResult.NO_PROPOSAL -> FeedMessage.INVALID
                    AcceptResult.CLOSED -> FeedMessage.CLOSED
                    AcceptResult.STALE -> FeedMessage.STALE
                },
            )
            if (r == AcceptResult.APPLIED ||
                r == AcceptResult.CLOSED ||
                r == AcceptResult.ENTRY_GONE
            ) {
                notifier.cancel(id)
            }
            if (r == AcceptResult.APPLIED) sync.syncNow()
        }

        fun dismiss(id: String) = react(id) { actions.dismiss(id) }

        /** Messages the owner has seen in the open feed are never notified later (review M4). */
        fun seen(ids: List<String>) = viewModelScope.launch { actions.seen(ids) }

        fun reply(id: String, text: String) {
            if (text.isNotBlank()) react(id) { actions.reply(id, text) }
        }

        fun feedback(id: String, f: Feedback) = react(id) {
            actions.feedback(id, if (f == Feedback.UP) MessageFeedback.UP else MessageFeedback.DOWN)
        }

        /** Every reaction is pushed so Claude sees it on the next run (US8 #8). */
        private fun react(id: String, block: suspend () -> Unit) = viewModelScope.launch {
            block()
            notifier.cancel(id) // handled here → no stale notification with Accept (review H2)
            sync.syncNow()
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
            private const val TICK_MILLIS = 60_000L
            private const val REFRESH_TIMEOUT = 10_000L

            /**
             * DR-03: coach notes as plain text — markdown markers (headings, bullets, emphasis) dropped, blank lines
             * collapsed. Blank → null, so the focus card hides.
             */
            fun focusText(markdown: String?): String? = markdown.orEmpty().lines()
                .map { line ->
                    line.trim()
                        .replace(HEADING, "")
                        .replace(BULLET, "• ")
                        .replace(EMPHASIS, "")
                        .trim()
                }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
                .takeIf { it.isNotBlank() }

            private val HEADING = Regex("^#{1,6}\\s*")
            private val BULLET = Regex("^[-*+]\\s+")
            private val EMPHASIS = Regex("[*_`]{1,3}")

            private fun expired(m: ClaudeMessageEntity, now: Long) =
                m.expiresAt != null &&
                    m.expiresAt <= now &&
                    m.state != MessageState.ACCEPTED &&
                    m.state != MessageState.DISMISSED

            private const val MINUTES_PER_HOUR = 60
            private const val MINUTES_PER_DAY = 24 * 60
            private val json = Json { ignoreUnknownKeys = true }

            private fun FeedFilter.matches(t: MessageType) = when (this) {
                FeedFilter.ALL -> true
                FeedFilter.CORRECTIONS -> t == MessageType.CORRECTION
                FeedFilter.SUMMARIES -> t == MessageType.SUMMARY
                FeedFilter.INSIGHTS -> t == MessageType.INSIGHT
            }

            private fun dayOf(item: FeedItem, all: List<ClaudeMessageEntity>, zone: java.time.ZoneId): LocalDate =
                Instant.ofEpochMilli(all.first { it.id == item.id }.deliverAt).atZone(zone).toLocalDate()

            fun toItem(m: ClaudeMessageEntity, zone: java.time.ZoneId): FeedItem {
                val open = m.state != MessageState.ACCEPTED && m.state != MessageState.DISMISSED
                val proposal = ClaudeActions.parseProposal(m.proposedChangeJson)?.takeIf { open }?.let { p ->
                    val card = parseCard(m.cardJson) as? ClaudeCardBody.Diff
                    FeedProposal(card?.rows ?: listOf(defaultRow(p)), p.item)
                }
                val local = Instant.ofEpochMilli(m.deliverAt).atZone(zone)
                return FeedItem(
                    id = m.id,
                    type = m.type,
                    title = m.title,
                    body = m.bodyMd,
                    time = "%02d:%02d".format(local.hour, local.minute),
                    card = if (proposal != null) null else parseCard(m.cardJson),
                    quickReplies = stringList(m.quickRepliesJson),
                    feedback = when (m.feedback) {
                        MessageFeedback.UP -> Feedback.UP
                        MessageFeedback.DOWN -> Feedback.DOWN
                        null -> null
                    },
                    reply = m.replyText,
                    proposal = proposal,
                )
            }

            private fun hhmm(millis: Long, zone: java.time.ZoneId): String =
                Instant.ofEpochMilli(millis).atZone(zone).let { "%02d:%02d".format(it.hour, it.minute) }

            private fun defaultRow(p: ProposedChange) = DiffRow(p.item.name, "—", p.item.kcal.roundKcal().toString())

            private fun stringList(text: String): List<String> = runCatching {
                json.parseToJsonElement(text).jsonArray.mapNotNull { (it as? JsonPrimitive)?.content }
            }.getOrDefault(emptyList())

            /** contract `card.kind`: diff | progress | table | checklist. Unknown/broken → no card (text shows). */
            fun parseCard(text: String?): ClaudeCardBody? = runCatching {
                val o = json.parseToJsonElement(text ?: return null).jsonObject
                when (o["kind"]?.jsonPrimitive?.content) {
                    "diff" -> ClaudeCardBody.Diff(
                        rows(o).mapNotNull { r ->
                            r.getOrNull(2)?.let { DiffRow(r[0], r[1], it) }
                        },
                    )
                    "progress" -> ClaudeCardBody.Progress(progressRows(o))
                    "table" -> ClaudeCardBody.Table(
                        (o["header"] as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty(),
                        rows(o),
                    )
                    "checklist" -> ClaudeCardBody.Checklist(
                        (o["items"] as JsonArray).map {
                            val i = it.jsonObject
                            i.getValue("text").jsonPrimitive.content to
                                (i["done"]?.jsonPrimitive?.booleanOrNull ?: false)
                        },
                    )
                    else -> null
                }
            }.getOrNull()

            private fun rows(o: JsonObject) = (o["rows"] as? JsonArray).orEmpty().map { r ->
                r.jsonArray.map { it.jsonPrimitive.content }
            }

            private fun progressRows(o: JsonObject): List<ProgressRow> {
                val list = (o["rows"] as? JsonArray)?.map { it.jsonObject } ?: listOf(o)
                return list.map {
                    val value = it["value"]?.jsonPrimitive?.floatOrNull ?: 0f
                    val goal = it["goal"]?.jsonPrimitive?.floatOrNull ?: 0f
                    ProgressRow(
                        it["label"]?.jsonPrimitive?.content.orEmpty(),
                        value,
                        goal,
                        "${value.roundKcal()} / ${goal.roundKcal()}",
                    )
                }
            }
        }
    }
