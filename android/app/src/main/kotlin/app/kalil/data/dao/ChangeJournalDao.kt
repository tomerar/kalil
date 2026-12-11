package app.kalil.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.data.entity.ChangeJournalEntity
import kotlinx.coroutines.flow.Flow

/** One group's facts (the same on all its rows) — what the bar and the sheet list. */
data class ChangeGroupRow(
    val groupId: String,
    val at: Long,
    val madeDay: String,
    val logicalDay: String,
    val area: Area,
    val kind: Kind,
    val source: Source,
    val summaryJson: String,
    val revertsGroupId: String?,
    val dismissedAt: Long?,
)

/**
 * 011 data-model §7. Only `ChangeWriter`, `ChangeJournalRepository`, the restore (`BackupSerializer`), the daily prune
 * and the medication-data delete (A-6) call it; the backup, the data repo, Claude and diagnostics never do (A-4).
 * The table has a `rowId` column (the data row's key) that SQLite also reads for `rowid`: insertion order is `_rowid_`.
 */
@Dao
interface ChangeJournalDao {
    @Insert
    suspend fun insertAll(rows: List<ChangeJournalEntity>)

    @Query("SELECT * FROM change_journal WHERE groupId = :groupId")
    suspend fun group(groupId: String): List<ChangeJournalEntity>

    /** Every group of the journal (≤ 30 days, pruned daily), one row each, newest first (same `at`: last written). */
    @Query(
        "SELECT groupId, MIN(at) AS at, madeDay, logicalDay, area, kind, source, summaryJson, revertsGroupId, " +
            "MAX(dismissedAt) AS dismissedAt FROM change_journal GROUP BY groupId ORDER BY at DESC, MAX(_rowid_) DESC",
    )
    fun groups(): Flow<List<ChangeGroupRow>>

    @Query(
        "SELECT groupId, MIN(at) AS at, madeDay, logicalDay, area, kind, source, summaryJson, revertsGroupId, " +
            "MAX(dismissedAt) AS dismissedAt FROM change_journal GROUP BY groupId ORDER BY at DESC, MAX(_rowid_) DESC",
    )
    suspend fun groupsNow(): List<ChangeGroupRow>

    @Query("UPDATE change_journal SET dismissedAt = :at WHERE groupId = :groupId")
    suspend fun dismiss(groupId: String, at: Long)

    /** Retention (T607): groups older than [cutoff] go; all rows of a group share `at`. */
    @Query("DELETE FROM change_journal WHERE at < :cutoff")
    suspend fun prune(cutoff: Long): Int

    /** F1-38: the newest group's `at` (null = an empty journal). */
    @Query("SELECT MAX(at) FROM change_journal")
    suspend fun newestAt(): Long?

    /** A restore replaced the data (A-23): the journal starts empty (round 5 Q5). */
    @Query("DELETE FROM change_journal")
    suspend fun clearAll()

    /** A-6: the medication module's rows go (its data delete or a module-only restore); 016 A-8: all five tables. */
    @Query(
        "DELETE FROM change_journal WHERE groupId IN (SELECT groupId FROM change_journal WHERE area = 'MED' " +
            "OR tableName IN ('med_dose', 'med_side_effect', 'med_task', 'medication', 'med_hunger'))",
    )
    suspend fun deleteMedGroups()

    /**
     * A-10: the newest group (not a revert) that changed a row — what a notification's Undo reverts. F1-04: only a
     * group where the row itself changed (role ROW), never one that only TOUCHed it (an item added to the meal).
     * Review 2 RR2: newest = last written (`_rowid_`), not the largest `at` — a clock set far ahead once must not win.
     */
    @Query(
        "SELECT groupId FROM change_journal WHERE tableName = :table AND rowId = :rowId AND kind != 'REVERT' " +
            "AND role = 'ROW' ORDER BY _rowid_ DESC LIMIT 1",
    )
    suspend fun latestGroupOf(table: String, rowId: String): String?

    /**
     * 011 review R6: the group that created [rowId] (a notification's log); null = none (before 1.9, or pruned).
     * RR2: the last written such group (`_rowid_`), never by `at`.
     */
    @Query(
        "SELECT groupId FROM change_journal WHERE tableName = :table AND rowId = :rowId AND beforeJson IS NULL " +
            "AND kind != 'REVERT' ORDER BY _rowid_ DESC LIMIT 1",
    )
    suspend fun createdBy(table: String, rowId: String): String?

    /** F1-05: every journal row written after [groupId]'s rows (the groups that came later), oldest first. */
    @Query(
        "SELECT * FROM change_journal WHERE _rowid_ > " +
            "(SELECT MAX(_rowid_) FROM change_journal WHERE groupId = :groupId) ORDER BY _rowid_",
    )
    suspend fun after(groupId: String): List<ChangeJournalEntity>

    @Query("SELECT COUNT(*) FROM change_journal")
    suspend fun count(): Int

    /** Every row, oldest first (tests; the sheet reads [groups]). */
    @Query("SELECT * FROM change_journal ORDER BY at, _rowid_")
    suspend fun all(): List<ChangeJournalEntity>
}
