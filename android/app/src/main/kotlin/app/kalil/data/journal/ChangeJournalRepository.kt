package app.kalil.data.journal

import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.GroupMeta
import app.kalil.core.journal.RowKey
import app.kalil.data.KalilDatabase
import app.kalil.data.dao.ChangeGroupRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** One change group as the bar and the sheet read it: its facts and its sentence data (null = the generic one). */
data class JournalGroup(val meta: GroupMeta, val summary: ChangeSummary?)

/**
 * 011 T605 (FR-H42, H43): what the change bar and the changes sheet read from the journal, and their actions — Undo,
 * redo (a revert of a revert) and ✕, all through [ChangeWriter]. Device-only (FR-H44): nothing here is exported.
 */
@Singleton
class ChangeJournalRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val writer: ChangeWriter,
    ) {
        /** Every group (≤ 30 days), newest first; decoded off the main thread (011 review R19). */
        fun groups(): Flow<List<JournalGroup>> = db.changeJournalDao().groups()
            .map { rows -> rows.map { it.group() } }
            .flowOn(Dispatchers.Default)

        /** P13 / D-80: medication groups show only while the module is on. */
        val medOn: Flow<Boolean> = db.medSettingsDao().observe().map { it?.enabled == true }.distinctUntilChanged()

        private val restoredRows = MutableSharedFlow<List<RowKey>>(extraBufferCapacity = RESTORED_BUFFER)

        /** Rows an Undo or redo from the bar just wrote: their screen scrolls to them and tints them for 2 s. */
        val restored: SharedFlow<List<RowKey>> = restoredRows.asSharedFlow()

        suspend fun revert(groupId: String): RevertResult = writer.revert(groupId).also { result ->
            if (result is RevertResult.Reverted) {
                restoredRows.tryEmit(db.changeJournalDao().group(groupId).map { RowKey(it.tableName, it.rowId) })
            }
        }

        suspend fun dismiss(groupId: String) = writer.dismiss(groupId)

        private fun ChangeGroupRow.group(): JournalGroup {
            val summary = ChangeSummary.decode(summaryJson)
            val fromDay = summary?.day?.takeIf { it != logicalDay } // C1: a move or copy also lists where it came from
            return JournalGroup(
                GroupMeta(groupId, at, madeDay, logicalDay, area, kind, source, revertsGroupId, dismissedAt, fromDay),
                summary,
            )
        }

        private companion object {
            const val RESTORED_BUFFER = 4
        }
    }
