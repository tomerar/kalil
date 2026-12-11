package app.kalil.data.journal

import androidx.room.withTransaction
import app.kalil.core.journal.Area
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.LaterGroup
import app.kalil.core.journal.Revert
import app.kalil.core.journal.RevertPlan
import app.kalil.core.journal.RowChange
import app.kalil.core.journal.RowKey
import app.kalil.core.journal.RowWrite
import app.kalil.core.journal.Source
import app.kalil.core.journal.SummaryOf
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ChangeJournalEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WriteClock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * What a change's caller knows that its rows don't (data-model §2): a hint for the area, a medication's name (D-80:
 * the only medication text a summary may hold), or a whole summary (a revert). Everything else is derived from the
 * rows ([SummaryOf]).
 */
data class ChangeHint(
    val area: Area? = null,
    val names: List<String> = emptyList(),
    val summary: ChangeSummary? = null,
    val revertsGroupId: String? = null,
    /** [names] read inside the change's transaction (no extra suspension before the write starts). */
    val namesOf: (suspend () -> List<String>)? = null,
    /** A fact only the writer knows, set on the summary after it is built (016 review R-2: the doses a pen added). */
    val adjust: ((ChangeSummary) -> ChangeSummary)? = null,
)

/**
 * 011 A-5: who made the change, set once at each entry point (a notification receiver, a widget, the tile, the Health
 * Connect sync, Claude from a notification); repository signatures don't change. Default: the user in the app.
 */
class ChangeSource(val source: Source) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ChangeSource>
}

/** The group the running change writes into (nested changes join it: one user action = one group). */
private class ActiveChange(val groupId: String, val hint: ChangeHint) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ActiveChange>
}

/**
 * 011 T603 (FR-H40, H41, H47; plan §2 + STEP 0 A-1…A-5): the one writer of the change journal.
 *
 * [change] runs a user action in one Room transaction (NonCancellable, B4) and, in that same transaction, journals
 * every row it wrote — recorded by [JournalRecorder], so a write path can't be missed (R61) — as one group with its
 * summary.
 * It **never takes `DataMutex`** (A-1): a backup's read transaction simply commits before or after it. Nested calls
 * join the outer group. A change that wrote nothing journals nothing.
 *
 * [revert] reverses a group (FR-H41): only while its rows are unchanged since (else [RevertResult.Changed], nothing
 * written); the revert is itself a change (kind REVERT) so it can be reverted again (redo).
 */
@Singleton
class ChangeWriter
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val stamps: WriteClock,
        /** D-94: where food written on a closed day leaves its question (the app's singleton; tests keep their own). */
        val dayLockAsks: DayLockAsks = DayLockAsks(),
    ) {
        /**
         * Runs [block] as one journaled change. D-94: food written on a day closed when it began rolls everything back
         * and throws [DayClosedException] (a cancellation: never a crash); its ask, with this same change to run again
         * once the day is open, waits in [dayLockAsks].
         */
        suspend fun <T> change(hint: ChangeHint = ChangeHint(), block: suspend () -> T): T {
            if (coroutineContext[ActiveChange] != null) return block()
            val groupId = UUID.randomUUID().toString()
            val active = ActiveChange(groupId, hint)
            val source = coroutineContext[ChangeSource]
            return try {
                withContext(NonCancellable + active) {
                    db.withTransaction {
                        // 011 review: set on the transaction's own thread (Room confines a transaction to one thread)
                        // and put back here — a context element leaked the group to the caller's thread under an
                        // undispatched Main, so an Undo event built after a change could carry a stale group.
                        val outer = CURRENT.get()
                        CURRENT.set(groupId)
                        try {
                            JournalRecorder.begin(db)
                            val result = block()
                            val touched = JournalRecorder.end(db)
                            journal(groupId, hint, rowsOf(touched))
                            result
                        } finally {
                            CURRENT.set(outer)
                        }
                    }
                }
            } catch (e: DayClosedException) {
                val ask = DayLockAsks.Ask(e.day) {
                    if (source == null) change(hint, block) else withContext(source) { change(hint, block) }
                }
                e.ask = ask
                dayLockAsks.post(ask)
                throw e
            }
        }

        /**
         * What a revert recomputes in its own transaction, whichever surface asked for it (011 review R2; A-2: the
         * fast from the food, D-54; the medication crash mask, R7). Prepared before the transaction (B5: a setting is
         * read outside it); the returned step runs after the revert's writes, or null = nothing for [Area].
         */
        fun interface RevertHook {
            suspend fun prepare(area: Area): (suspend () -> Unit)?
        }

        private val revertHooks = java.util.concurrent.ConcurrentHashMap<String, RevertHook>()

        /** Registers [hook] under [key] (a repository built again replaces its own; never two of one kind). */
        fun onRevert(key: String, hook: RevertHook) {
            revertHooks[key] = hook
        }

        /** Reverses [groupId] (an undo, or a redo when it is itself a revert). */
        suspend fun revert(groupId: String): RevertResult {
            val rows = db.changeJournalDao().group(groupId)
            // Only bookkeeping or derived rows (a recomputed fast, a stamp): nothing the user would call a change.
            if (rows.none { it.role != app.kalil.core.journal.Role.TOUCH }) return RevertResult.Missing
            val original = ChangeSummary.decode(rows.first().summaryJson)
            val recompute = revertHooks.values.mapNotNull { it.prepare(rows.first().area) }
            var outcome: RevertResult = RevertResult.Missing
            try {
                change(ChangeHint(summary = SummaryOf.revertOf(original), revertsGroupId = groupId)) {
                    // F1-08 (H1-5): the group as it is inside this transaction — a restore that landed since the read
                    // above emptied the journal: nothing is written (never the old rows over the restored data).
                    val fresh = db.changeJournalDao().group(groupId)
                    if (fresh.map { it.id }.toSet() != rows.map { it.id }.toSet()) return@change
                    val group = fresh.map { it.toRowChange() }
                    val sql = db.openHelper.writableDatabase
                    val current = group.groupBy { it.table }.flatMap { (table, changes) ->
                        val found = JournalRecorder.read(sql, table, changes.map { it.rowId })
                        changes.map { it.key to found[it.rowId] }
                    }.toMap()
                    // F1-05: a row this group wrote that a later change (still in effect) TOUCHed is changed since.
                    val later = db.changeJournalDao().after(groupId).groupBy { it.groupId }.map { (id, rs) ->
                        LaterGroup(id, rs.first().revertsGroupId, rs.map { RowKey(it.tableName, it.rowId) to it.role })
                    }
                    // 016 A-6: the medication rules (slots, 5 active, a plan change with later doses).
                    val (planned, refusal) = guarded(sql, group, Revert.plan(group, current, later), current)
                    outcome = when (val plan = planned) {
                        is RevertPlan.Changed -> RevertResult.Changed(plan.rows, refusal)
                        is RevertPlan.Ready -> liveClash(sql, plan, current)?.let {
                            RevertResult.Changed(listOf(it))
                        } ?: run {
                            // One stamp for the whole revert, newer than every row it writes (B1; CR3-07).
                            val stamp = stamps.stampAll(
                                current.values.mapNotNull { it?.long(JournalTables.UPDATED_AT) },
                            )
                            val byKey = group.associateBy { it.key }
                            plan.writes.forEach {
                                apply(it, current[RowKey(it.table, it.rowId)], stamp, byKey[RowKey(it.table, it.rowId)])
                            }
                            if (unchangedBy(sql, current)) {
                                throw NothingToRevert(
                                    group.filter { it.role != app.kalil.core.journal.Role.TOUCH }.map { it.key },
                                )
                            }
                            recompute.forEach { it() }
                            RevertResult.Reverted(currentGroupId()!!)
                        }
                    }
                }
            } catch (e: NothingToRevert) {
                // F1-34 (H1-8): the group's rows are already as it found them (a later change put them back): no
                // phantom REVERT and no stamp (rolled back) — changed since (FR-H41: they no longer match `after`).
                outcome = RevertResult.Changed(e.rows)
            }
            return outcome
        }

        /** 016 A-6: [plan] with the medication rules applied ([MedRevertGuard]), or refused with the rule's reason. */
        private fun guarded(
            sql: androidx.sqlite.db.SupportSQLiteDatabase,
            group: List<RowChange>,
            plan: RevertPlan,
            current: Map<RowKey, JsonObject?>,
        ): Pair<RevertPlan, RevertRefusal?> = when (plan) {
            is RevertPlan.Changed -> plan to null
            is RevertPlan.Ready -> when (val v = MedRevertGuard.check(sql, group, plan, current)) {
                is MedRevertGuard.Verdict.Go -> v.plan to null
                is MedRevertGuard.Verdict.Refuse -> RevertPlan.Changed(v.rows) to v.reason
            }
        }

        /** F1-34: every row of [before] reads as it did, bookkeeping aside — the revert's writes changed nothing. */
        private fun unchangedBy(
            sql: androidx.sqlite.db.SupportSQLiteDatabase,
            before: Map<RowKey, JsonObject?>,
        ): Boolean =
            before.keys.groupBy { it.table }.all { (table, keys) ->
                val now = JournalRecorder.read(sql, table, keys.map { it.rowId })
                keys.all { key -> now[key.rowId]?.content() == before[key]?.content() }
            }

        private fun JsonObject.content() = JsonObject(filterKeys { it !in JournalTables.BOOKKEEPING })

        /** F1-34: thrown inside a revert's transaction to roll back a revert that changed nothing. */
        private class NothingToRevert(val rows: List<RowKey>) : RuntimeException()

        /**
         * 011 review R4, R9: a revert that would bring a row back to life while another live row holds its key (a
         * weigh-in per day; a Claude answer's fingerprint, A-20) — the newer one, outside this group — is refused
         * like a change made since: its first clashing row, which the UI opens („נערך אחרי זה“). Nothing is written.
         */
        private fun liveClash(
            sql: androidx.sqlite.db.SupportSQLiteDatabase,
            plan: RevertPlan.Ready,
            current: Map<RowKey, JsonObject?>,
        ): RowKey? {
            val tombstoned = plan.writes.filter { it.tombstone }.map { RowKey(it.table, it.rowId) }.toSet()
            return plan.writes.asSequence().mapNotNull { write ->
                val (keyColumn, key) = revivedKey(write, current[RowKey(write.table, write.rowId)])
                    ?: return@mapNotNull null
                sql.query(
                    "SELECT id FROM `${write.table}` WHERE `$keyColumn` = ? AND deletedAt IS NULL AND id != ?",
                    arrayOf<Any?>(key, write.rowId),
                ).use { c -> buildList { while (c.moveToNext()) add(RowKey(write.table, c.getString(0))) } }
                    .firstOrNull { it !in tombstoned }
            }.firstOrNull()
        }

        /** The one-live key column and value of a row [write] brings back to life (dead [now], live after), or null. */
        private fun revivedKey(write: RowWrite, now: JsonObject?): Pair<String, String>? {
            val keyColumn = JournalTables.ONE_LIVE_PER[write.table] ?: return null
            val after = write.applyTo(now, 0L)
            val liveAfter = !write.tombstone && (after[JournalTables.DELETED_AT] ?: JsonNull) == JsonNull
            val liveNow = now != null && (now[JournalTables.DELETED_AT] ?: JsonNull) == JsonNull
            val key = (after[keyColumn] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
            return if (liveAfter && !liveNow && key != null) keyColumn to key else null
        }

        /**
         * 011 A-10: reverts the newest group that touched each of [rowIds] (one revert per group). Returns the ids it
         * could not revert (no group: written before 1.9; or changed since), for the caller's old path. [soleRow]
         * (Recently deleted, review R12): only a group whose one row in [table] is that row — restoring one meal of a
         * bulk delete brings back that meal, never the whole group (the caller's per-row restore does, journaled).
         */
        suspend fun revertWrites(table: String, rowIds: List<String>, soleRow: Boolean = false): List<String> {
            val dao = db.changeJournalDao()
            val byGroup = rowIds.groupBy { dao.latestGroupOf(table, it) }
            return byGroup.flatMap { (group, ids) ->
                val sole = !soleRow ||
                    group != null &&
                    dao.group(group).filter { it.tableName == table }.map { it.rowId }.toSet() ==
                    ids.toSet()
                if (group != null && sole && revert(group) is RevertResult.Reverted) emptyList() else ids
            }
        }

        /**
         * 011 review R6 (A-5): [block] as one change, with the group it journaled (null = it wrote nothing) — what a
         * notification's Undo carries, so it reverts exactly that change.
         */
        suspend fun <T> changeWithGroup(hint: ChangeHint = ChangeHint(), block: suspend () -> T): Pair<T, String?> {
            var group: String? = null
            val result = change(hint) { block().also { group = currentGroupId() } }
            return result to group?.takeIf { db.changeJournalDao().group(it).isNotEmpty() }
        }

        /** 011 review R6: the group that created [rowId] in [table] (a notification's new row). */
        suspend fun createdBy(table: String, rowId: String): String? = db.changeJournalDao().createdBy(table, rowId)

        /**
         * 011 review R6 (A-5, FR-H41): a notification's Undo. With the group the notification wrote, exactly that
         * group is reverted — changed since, nothing is written (the change stays in „שינויים“), never an inverse
         * that would undo his later edit. Without one (an answer posted before 1.9): [legacy], the old inverse.
         */
        suspend fun undoNotification(groupId: String?, legacy: suspend () -> Unit) {
            if (groupId != null) revert(groupId) else legacy()
        }

        /** The change bar's ✕ (all rows of the group). */
        suspend fun dismiss(groupId: String) = db.changeJournalDao().dismiss(groupId, clock.nowMillis())

        private fun apply(write: RowWrite, current: JsonObject?, stamp: Long, change: RowChange?) {
            val values = write.values.filterKeys { it != JournalTables.UPDATED_AT && it != "id" }.toMutableMap()
            // A meal put back as it was "not edited since its import" stays so (importedAt = updatedAt, T420b).
            val before = change?.before
            val imported = before?.long(IMPORTED_AT)
            if (IMPORTED_AT in values && imported != null && imported == before.long(JournalTables.UPDATED_AT)) {
                values[IMPORTED_AT] = JsonPrimitive(stamp)
            }
            if (write.tombstone) values[JournalTables.DELETED_AT] = JsonPrimitive(stamp)
            values[JournalTables.UPDATED_AT] = JsonPrimitive(stamp)
            val sql = db.openHelper.writableDatabase
            val args = values.values.map { it.sqlValue() }
            if (current != null) {
                val sets = values.keys.joinToString(", ") { "`$it` = ?" }
                sql.execSQL("UPDATE `${write.table}` SET $sets WHERE id = ?", (args + write.rowId).toTypedArray())
            } else {
                val cols = (values.keys + "id").joinToString(", ") { "`$it`" }
                val marks = (values.keys + "id").joinToString(", ") { "?" }
                sql.execSQL("INSERT INTO `${write.table}` ($cols) VALUES ($marks)", (args + write.rowId).toTypedArray())
            }
        }

        /**
         * F1-38: a new change's `at` — just after the newest group when the clock reads at or before it (a clock set
         * back). F1-63 (BUG-097): a newest group further ahead than [JournalRetention.WAIT_MS] came from a clock set
         * far ahead once; trusting it would date every later change in that future, so the time now is used.
         */
        private fun changeAt(now: Long, newest: Long?): Long = when {
            newest == null || now > newest -> now
            newest - now > JournalRetention.WAIT_MS -> now
            else -> newest + 1
        }

        // A row that ends as it began (inserted and removed, or written with the same values) isn't a change.
        private fun rowsOf(touched: List<JournalRecorder.Touched>) = touched.filter { it.before != it.after }.map { t ->
            RowChange(t.key.table, t.key.rowId, JournalTables.roleOf(t.key.table, t.before, t.after), t.before, t.after)
        }

        private suspend fun journal(groupId: String, hint: ChangeHint, rows: List<RowChange>) {
            // D-94 (T612a): food on a day closed when this change began rolls the whole change back.
            DayLockGuard.check(db.openHelper.writableDatabase, hint, rows)
            // Only bookkeeping or derived rows (a recomputed fast, a stamp): nothing the user would call a change.
            if (rows.none { it.role != app.kalil.core.journal.Role.TOUCH }) return
            val names = hint.namesOf?.invoke() ?: hint.names
            val summary = (hint.summary ?: SummaryOf.rows(rows, hint.area, names)).let {
                if (it.area == Area.MED && names.isEmpty()) it.copy(names = emptyList()) else it
            }.let { hint.adjust?.invoke(it) ?: it }
            // F1-38 (H1-11): never behind the newest group — a clock set back can't put this change behind older ones
            // (the bar, „שינויים“ and a notification's Undo read the newest group by `at`).
            val at = changeAt(clock.nowMillis(), db.changeJournalDao().newestAt())
            val madeDay = clock.today()
            val source = coroutineContext[ChangeSource]?.source ?: Source.APP
            val summaryJson = summary.encode()
            db.changeJournalDao().insertAll(
                rows.map { r ->
                    ChangeJournalEntity(
                        id = UUID.randomUUID().toString(),
                        groupId = groupId,
                        at = at,
                        madeDay = madeDay,
                        logicalDay = summary.toDay ?: summary.day ?: madeDay,
                        area = summary.area,
                        kind = summary.kind,
                        source = source,
                        tableName = r.table,
                        rowId = r.rowId,
                        role = r.role,
                        beforeJson = r.before?.toString(),
                        afterJson = r.after?.toString(),
                        afterUpdatedAt = (r.after?.get(JournalTables.UPDATED_AT) as? JsonPrimitive)?.longOrNull,
                        summaryJson = summaryJson,
                        revertsGroupId = hint.revertsGroupId,
                    )
                },
            )
        }

        private fun ChangeJournalEntity.toRowChange() = RowChange(
            table = tableName,
            rowId = rowId,
            role = role,
            before = beforeJson?.let(::parse),
            after = afterJson?.let(::parse),
        )

        companion object {
            private val CURRENT = ThreadLocal<String?>()

            /** 011 review R6: the extra that carries a notification answer's change group to its Undo. */
            const val EXTRA_GROUP = "app.kalil.changeGroup"
            private const val IMPORTED_AT = "importedAt"

            private fun JsonObject.long(field: String): Long? = (this[field] as? JsonPrimitive)?.longOrNull

            /**
             * The group of the change running on this thread (null outside one): an Undo event built inside a change
             * carries it (011 T603), so its Undo can revert exactly that group.
             */
            fun currentGroupId(): String? = CURRENT.get()

            /** A writer for a repository built by hand around [db] (tests); the app always injects the singleton. */
            fun forDatabase(
                db: KalilDatabase,
                clock: DayClock,
                asks: DayLockAsks = DayLockAsks(),
            ) = ChangeWriter(db, clock, WriteClock.forDatabase(clock, db), asks)

            private fun parse(text: String): JsonObject =
                kotlinx.serialization.json.Json.parseToJsonElement(text) as JsonObject

            private fun kotlinx.serialization.json.JsonElement.sqlValue(): Any? {
                if (this == JsonNull || this !is JsonPrimitive) return null
                if (isString) return content
                // F1-33 (H1-6): a JSON boolean (the field-wise default „no state“) is SQLite's INTEGER 0/1, never TEXT.
                booleanOrNull?.let { return if (it) 1L else 0L }
                return longOrNull ?: doubleOrNull ?: content
            }
        }
    }

/**
 * A repository's write as one change — or as is when the repository was built without a writer (a DAO-level test).
 * Never `?:` on [ChangeWriter.change]: a block that returns null would run twice.
 */
suspend fun <T> ChangeWriter?.record(hint: ChangeHint = ChangeHint(), block: suspend () -> T): T =
    if (this == null) block() else change(hint, block)

/** The outcome of [ChangeWriter.revert]. */
sealed interface RevertResult {
    /** Reverted by the new group [groupId] (kind REVERT). */
    data class Reverted(val groupId: String) : RevertResult

    /**
     * Rows edited since (FR-H41: „השתנה מאז“ → open the first one); nothing was written. 016 A-6: [reason] when the
     * refusal is a rule rather than a later edit (null = changed since).
     */
    data class Changed(val rows: List<RowKey>, val reason: RevertRefusal? = null) : RevertResult

    /** No such group (pruned, or a restore emptied the journal). */
    data object Missing : RevertResult
}
