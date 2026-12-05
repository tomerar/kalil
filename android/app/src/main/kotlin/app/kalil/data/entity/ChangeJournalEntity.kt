package app.kalil.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Role
import app.kalil.core.journal.Source

/**
 * 011 (schema 6, D-88, data-model §1 + STEP 0 A-2/A-3): one row per data row a change group touched. Device-only:
 * never in Kalil's backup file or the data repo (FR-H45, `JournalNotExportedTest`); cleared by a restore (A-23).
 * No column is named `updatedAt`, so the journal stays out of `WriteClock.maxUpdatedAt` (A-22).
 */
@Entity(
    tableName = "change_journal",
    indices = [Index("logicalDay", "at"), Index("groupId"), Index("madeDay", "at")],
)
data class ChangeJournalEntity(
    @PrimaryKey val id: String,
    /** One user action = one group (all rows of one `ChangeWriter.change {}`). */
    val groupId: String,
    /** Epoch ms; the same on every row of a group. */
    val at: Long,
    /** A-3: the logical day the change was made (the bar and the sheet list by it, round 5 Q8). */
    val madeDay: String,
    /** The logical day the change affects (a copy: the target day). */
    val logicalDay: String,
    val area: Area,
    val kind: Kind,
    val source: Source,
    val tableName: String,
    val rowId: String,
    /** A-2: ROW (snapshot + precondition), TOUCH (bookkeeping, never reverted), DELTA (counters, inverse). */
    val role: Role,
    /** The row before (column → value JSON); null = it didn't exist. */
    val beforeJson: String?,
    /** The row after; never null for user data (deletes are tombstones). */
    val afterJson: String?,
    /** The row's `updatedAt` after the write (informational; the precondition compares content, A-2). */
    val afterUpdatedAt: Long?,
    /** `:core` `ChangeSummary`, locale-free; the same on every row of a group. */
    val summaryJson: String,
    /** Set on REVERT groups: the group they reverse (redo = a revert of a revert). */
    val revertsGroupId: String? = null,
    /** The change bar's ✕, written on all rows of the group (a tab switch never sets it). */
    val dismissedAt: Long? = null,
)
