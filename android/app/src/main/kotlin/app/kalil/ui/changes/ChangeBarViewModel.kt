package app.kalil.ui.changes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.journal.BarAction
import app.kalil.core.journal.ChangeGroups
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.GroupMeta
import app.kalil.core.journal.Kind
import app.kalil.core.journal.RowKey
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.DayClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the change bar shows (ux §6.2): the group, its sentence data, its action, today's count, a blocked Undo. */
data class BarUi(
    val group: GroupMeta,
    val summary: ChangeSummary?,
    val action: BarAction,
    val count: Int,
    /** „<name> נערך אחרי זה“: the rows changed since, when Undo could not run (nothing was written). */
    val changedSince: List<RowKey>? = null,
    /** 016 A-6 (review R-3): why Undo was refused beyond "changed since" — said instead of it. */
    val refusal: app.kalil.data.journal.RevertRefusal? = null,
)

/** An Undo that could not run: the rows changed since and, for a medication rule (A-6), the reason. */
data class Blocked(val rows: List<RowKey>, val reason: app.kalil.data.journal.RevertRefusal? = null)

/**
 * 011 T605 (FR-H42, H46, ux §6.3): the change bar's state machine, read from the journal — so it has no timeout, a
 * tab switch never hides it, and after process death the newest undismissed change of today is back. Activity-scoped
 * (one bar above every tab).
 */
@HiltViewModel
class ChangeBarViewModel
    @Inject
    constructor(
        private val journal: ChangeJournalRepository,
        private val clock: DayClock,
    ) : ViewModel() {
        /** Re-reads the bar when the day may have moved on; the day itself is read from the clock on each update. */
        private val today = MutableStateFlow<String?>(null)
        private val blocked = MutableStateFlow<Pair<String, Blocked>?>(null)

        /** 016 A-1: the medication area (or one of its sheets) is on screen — only then MED groups show. */
        private val inMedArea = MutableStateFlow(false)

        val state: StateFlow<BarUi?> = combine(journal.groups(), journal.medOn, inMedArea, today, blocked) {
            groups,
            moduleOn,
            inArea,
            _,
            b,
            ->
            val medOn = moduleOn && inArea
            // F1-10: the clock's day, not the one read at the last resume — Kalil may stay open across 04:00.
            val day = clock.today()
            val metas = groups.map { it.meta }
            val shown = ChangeGroups.bar(metas, day, medOn)
            shown?.let { g ->
                val action = ChangeGroups.barAction(g, metas)
                BarUi(
                    group = g,
                    summary = sentenceOf(groups.first { it.meta.groupId == g.groupId }.summary, g, action, metas),
                    action = action,
                    count = ChangeGroups.barCount(metas, day, medOn),
                    changedSince = b?.takeIf { it.first == g.groupId }?.second?.rows,
                    refusal = b?.takeIf { it.first == g.groupId }?.second?.reason,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

        init {
            refreshDay()
        }

        /**
         * 014 T671 (FR-V40, D-105): the save moments, one per change made from now on — read from the journal, never
         * written (the moment writes nothing). The groups in the journal when collection starts are the baseline, so
         * a bar restored after process death or a rotation plays no moment. [SaveMoments.of] keeps only his own
         * saves in the app (as the bar, A-12): logging adds, a closed day; edits, moves, deletes, undo/redo and
         * medication get only the count-ups the data plays.
         */
        val moments: Flow<app.kalil.core.brand.SaveMomentEffects> = flow {
            var known: Set<String>? = null
            journal.groups().collect { groups ->
                val seen = known
                known = groups.mapTo(HashSet()) { it.meta.groupId }
                if (seen == null) return@collect
                groups.filter { it.meta.groupId !in seen }
                    .sortedBy { it.meta.at }
                    .forEach { g ->
                        app.kalil.core.brand.SaveMoments.of(
                            g.meta.kind,
                            g.meta.area,
                            g.meta.source,
                            g.summary?.dayAction,
                        )
                            ?.let { emit(it) }
                    }
            }
        }

        /** 016 A-1: the frame says whether the medication area is on screen (outside it, MED is as if off). */
        fun medAreaShown(shown: Boolean) {
            inMedArea.value = shown
        }

        /** A new logical day hides the bar (ux §6.3); called when the app comes back to the foreground. */
        fun refreshDay() {
            viewModelScope.launch { today.value = clock.today() }
        }

        /** BUG-074: how often the bar on screen re-reads the day (tests may shorten it). */
        internal var dayTickMs: Long = DAY_TICK_MS

        /**
         * BUG-074 (ux §6.3, J19): with Kalil left open across 04:00 nothing re-read the day, so yesterday's sentence
         * stayed on the bar (F1-10 made its Undo safe, not gone). While the bar is on screen this ticks every minute
         * (off the main thread) and the host calls [refreshDay]; [today] only emits when the day really changed.
         */
        internal val dayTicks: Flow<Unit> = flow {
            while (true) {
                delay(dayTickMs)
                emit(Unit)
            }
        }.flowOn(Dispatchers.Default)

        private val taps = TapGuard()

        /** 011 review R11: the window after an action in which another tap is the same tap (tests may shorten it). */
        internal var tapWindowMs: Long
            get() = taps.windowMs
            set(value) {
                taps.windowMs = value
            }

        /**
         * „בטל“ or the effect verb: both revert the shown group (a redo is the revert of the revert). 011 review R11:
         * a double tap acts once — taps while a revert runs, or within [tapWindowMs] after it, are ignored.
         */
        fun act() {
            val g = state.value?.group ?: return
            if (!taps.start()) return
            viewModelScope.launch {
                try {
                    // F1-10: a bar left on screen across the day start never reverts yesterday's change; it hides.
                    if (g.madeDay != clock.today()) {
                        refreshDay()
                        return@launch
                    }
                    val result = journal.revert(g.groupId)
                    blocked.value = (result as? RevertResult.Changed)?.let { g.groupId to Blocked(it.rows, it.reason) }
                } finally {
                    taps.end()
                }
            }
        }

        /**
         * A revert's summary names what it reverted; a redo (a revert of a revert) is the original change again, so
         * its sentence reads as the original („נמחק: …“), never as an undo.
         */
        private fun sentenceOf(
            summary: ChangeSummary?,
            group: GroupMeta,
            action: BarAction,
            groups: List<GroupMeta>,
        ): ChangeSummary? = when {
            summary == null || group.kind != Kind.REVERT -> summary
            action is BarAction.Redo -> summary.copy(kind = Kind.REVERT, revertsKind = action.originalKind)
            else -> ChangeGroups.originalKindOf(group, groups)?.let { summary.copy(kind = it, revertsKind = null) }
        }

        /** ✕: stored on the group, so it stays hidden after a restart. */
        fun dismiss() {
            val g = state.value?.group ?: return
            viewModelScope.launch { journal.dismiss(g.groupId) }
        }
    }

/** BUG-074: the bar re-reads the day once a minute while it is on screen. */
private const val DAY_TICK_MS = 60_000L
