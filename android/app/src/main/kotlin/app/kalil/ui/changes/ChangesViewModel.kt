package app.kalil.ui.changes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.journal.Area
import app.kalil.core.journal.ChangeGroups
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.RowKey
import app.kalil.core.journal.SheetRow
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.DayClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** One row as the sheet draws it: the core row, its sentence data, and the rows changed since a refused Undo. */
data class ChangeRowUi(
    val row: SheetRow,
    val summary: ChangeSummary?,
    val changedSince: List<RowKey>? = null,
    /** 016 A-6 (review R-3): why its Undo was refused, said instead of "changed since". */
    val refusal: app.kalil.data.journal.RevertRefusal? = null,
)

/** The sheet (ux §7): the shown day, its rows, the days with changes, and whether a restore emptied the history. */
data class ChangesUi(
    val today: String,
    val day: String,
    val rows: List<ChangeRowUi>,
    val days: List<Pair<String, Int>>,
    val deletedOnly: Boolean,
    val area: Area?,
    val afterRestore: Boolean,
)

private data class Filters(val day: String?, val deletedOnly: Boolean, val area: Area?, val medShown: Boolean = false)

/**
 * 011 T606 (FR-H43, H44, ux §7, C1): today's changes and any day's within 30 days. „בטל“ on a row reverts its group
 * (an older change too, while newer ones exist — F62); a refused one says what changed since and writes nothing.
 */
@HiltViewModel
class ChangesViewModel
    @Inject
    constructor(
        private val journal: ChangeJournalRepository,
        private val clock: DayClock,
        private val deviceLocal: app.kalil.data.local.DeviceLocalStore? = null,
    ) : ViewModel() {
        private val today = MutableStateFlow<String?>(null)
        private val filters = MutableStateFlow(Filters(null, deletedOnly = false, area = null))
        private val blocked = MutableStateFlow<Map<String, Blocked>>(emptyMap())
        private val restoredRecently = MutableStateFlow(false)

        val state: StateFlow<ChangesUi?> = combine(
            journal.groups(),
            journal.medOn,
            today,
            filters,
            combine(blocked, restoredRecently) { b, r -> b to r },
        ) { groups, moduleOn, now, f, (b, restored) ->
            // 016 A-1: MED groups only when the sheet was opened from the medication area's 🕒.
            val medOn = moduleOn && f.medShown
            now?.let {
                val day = f.day ?: now
                val metas = groups.map { it.meta }
                val summaries = groups.associate { it.meta.groupId to it.summary }
                ChangesUi(
                    today = now,
                    day = day,
                    rows = ChangeGroups.sheet(metas, day, f.deletedOnly, f.area, medOn).map { row ->
                        ChangeRowUi(
                            row,
                            summaries[row.group.groupId],
                            b[row.group.groupId]?.rows,
                            b[row.group.groupId]?.reason,
                        )
                    },
                    days = ChangeGroups.days(metas.filter { medOn || it.area != Area.MED }),
                    deletedOnly = f.deletedOnly,
                    area = f.area,
                    afterRestore = restored,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

        init {
            viewModelScope.launch {
                today.value = clock.today()
                val reset = runCatching { deviceLocal?.journalResetAt() }.getOrNull()
                restoredRecently.value = reset != null && clock.nowMillis() - reset < RETENTION_MS
            }
        }

        fun showDay(day: String?) {
            filters.value = filters.value.copy(day = day)
        }

        fun yesterday(): String? = today.value?.let { LocalDate.parse(it).minusDays(1).toString() }

        fun deletedOnly(on: Boolean) {
            filters.value = filters.value.copy(deletedOnly = on)
        }

        /** 🕒 in an area opens the sheet pre-filtered to it (null = every area). */
        fun area(area: Area?) {
            filters.value = filters.value.copy(area = area, medShown = area == Area.MED)
        }

        private val taps = TapGuard()

        /** 011 review R11: the window after an action in which another tap is the same tap (tests may shorten it). */
        internal var tapWindowMs: Long
            get() = taps.windowMs
            set(value) {
                taps.windowMs = value
            }

        /** A row's „בטל“ / effect verb; 011 review R11: a double tap acts once (see [TapGuard]). */
        fun revert(groupId: String) {
            if (!taps.start()) return
            viewModelScope.launch {
                try {
                    val result = journal.revert(groupId)
                    blocked.value = if (result is RevertResult.Changed) {
                        blocked.value + (groupId to Blocked(result.rows, result.reason))
                    } else {
                        blocked.value - groupId
                    }
                } finally {
                    taps.end()
                }
            }
        }

        private companion object {
            const val RETENTION_MS = 30L * 24 * 3_600_000
        }
    }
