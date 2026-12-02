package app.kalil.data.repo

import app.kalil.core.habits.FastFood
import app.kalil.core.habits.FastLog
import app.kalil.core.habits.FastLogChanges
import app.kalil.core.habits.FastLogInput
import app.kalil.core.habits.FastLogState
import app.kalil.core.habits.FastRow
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.settings.SettingsStore
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * B9 (G15, D4-01): food and drinks up to this many kcal don't break a fast — the `fastBreakKcal` DataStore key (T445;
 * default [FastLog.DEFAULT_BREAK_KCAL], 0 = strict). Read before a food-write transaction starts (B5).
 */
open class FastBreakThreshold(
    private val read: suspend () -> Int,
    /** NEW-04: fast-log rows stamped before this are 1.3 rows (see [legacyBefore]). */
    private val legacy: suspend () -> Long = { Long.MIN_VALUE },
) {
    @Inject
    constructor(settings: SettingsStore) : this({ settings.fastBreakKcal() }, { settings.legacyFastsCutoff() })

    /** No settings at hand (a repository built by hand in a test): the default, and no 1.3 rows. */
    constructor() : this({ FastLog.DEFAULT_BREAK_KCAL })

    open suspend fun kcal(): Int = read()

    /**
     * NEW-04: the WriteClock stamp taken when T445's one-time re-encoding ran — rows written before it (by 1.3, or a
     * 1.3 backup restored later) may hold a hand end stored like a meal; every later row says what it is.
     */
    open suspend fun legacyBefore(): Long = legacy()
}

/** A button or edit on the fast log (T445): from the recomputed rows, the row to write, or null for nothing. */
internal fun interface FastAction {
    fun apply(rows: List<FastRow>, plan: FastingPlan, now: ZonedDateTime): FastRow?
}

/**
 * The fast-recompute step of every food write and every fast-log write (B4, B5; SM-T-01, T-02, T-08, T-09): called
 * inside a Room transaction, it maps the saved state to the pure `:core` [FastLog.recompute], applies an optional
 * [FastAction] (Start fast, End fast, an edited time) on the recomputed rows, recomputes again and writes the
 * difference with the [WriteClock]. No Mutex: Room transactions serialize the writers (B5), and deterministic ids
 * make two recomputes of the same night write the same row (≤ 1 ACTIVE).
 */
internal class FoodFastStep(
    private val db: KalilDatabase,
    private val clock: DayClock,
    private val stamps: WriteClock,
) {
    /**
     * True when [action] produced a row (without one: always true once the recompute is written). [legacyBefore] =
     * [FastBreakThreshold.legacyBefore], read before the transaction like the threshold (B5).
     */
    suspend fun run(fastBreakKcal: Int, action: FastAction? = null, legacyBefore: Long = Long.MIN_VALUE): Boolean {
        val nowMs = clock.nowMillis()
        val plan = plan()
        // Only fasts that may still change: history stays as it was decided (no food query reaches that far back).
        val live = db.fastLogDao().all().filter {
            it.deletedAt == null && (it.status == FastStatus.ACTIVE || it.plannedEndAt > nowMs - KEEP)
        }
        if (live.isEmpty() && plan.mode != FastingMode.INTERMITTENT) return action == null
        val since = minOf(live.minOfOrNull { it.startAt } ?: nowMs, nowMs - KEEP)
        val foods = db.foodEntryDao().kcalSince(since).map { FastFood(it.loggedAt, it.kcal.roundToInt()) } +
            // 008 A-1: a snapped photo is food — its kcal unknown until he finishes it.
            db.foodEntryDao().waitingPhotoTimesSince(since).map { FastFood(it, 0, unknownKcal = true) }
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), clock.zone())
        // 1.3 stored "End fast" like a meal (BROKEN_EARLY at that moment). A 1.3 food-broken fast ends where some
        // entry — live or deleted — was eaten; one that ends where none was is a hand end and is passed as one, so it
        // is never reopened (a guard for 1.3 rows restored after the one-time re-encoding, T445). NEW-04: only rows
        // stamped before that re-encoding — a later row whose breaking meal moved away is reopened.
        val eaten = db.foodEntryDao().loggedTimesSince(since).toSet()
        val rows = live.map { e ->
            val r = e.toRow()
            val end = r.actualEndAt
            val legacyHandEnd = e.updatedAt < legacyBefore && r.state is FastLogState.BrokenByFood
            if (legacyHandEnd && end != null && end !in eaten) r.copy(plannedEndAt = end) else r
        }
        val input = FastLogInput(rows, foods, plan, fastBreakKcal)
        var result = FastLog.recompute(input, now).applyTo(rows)
        var acted = action == null
        action?.apply(result, plan, now)?.let { row ->
            acted = true
            val withAction = FastLogChanges(upserts = listOf(row)).applyTo(result)
            result = FastLog.recompute(input.copy(rows = withAction), now).applyTo(withAction)
        }
        write(rows, result, nowMs)
        return acted
    }

    /** T445: 1.3 hand-ended fasts re-encoded once ([FastLog.markLegacyHandEnds]); every row, live or old. */
    suspend fun markLegacyHandEnds(): Int {
        val rows = db.fastLogDao().all().filter { it.deletedAt == null }.map { it.toRow() }
        val eaten = db.foodEntryDao().loggedTimesSince(Long.MIN_VALUE).map { FastFood(it, 0) }
        val marked = FastLog.markLegacyHandEnds(rows, eaten)
        write(rows, FastLogChanges(upserts = marked).applyTo(rows), clock.nowMillis())
        return marked.size
    }

    private suspend fun write(before: List<FastRow>, after: List<FastRow>, nowMs: Long) {
        val old = before.associateBy { it.id }
        val upserts = after.filter { old[it.id] != it }
        val removed = before.map { it.id } - after.map { it.id }.toSet()
        if (upserts.isEmpty() && removed.isEmpty()) return
        val byId = db.fastLogDao().all().associateBy { it.id }
        upserts.forEach { row ->
            val stored = byId[row.id]
            val at = stamps.stamp(stored?.updatedAt ?: Long.MIN_VALUE)
            db.fastLogDao().upsert(
                FastLogEntity(
                    id = row.id,
                    createdAt = stored?.createdAt ?: nowMs,
                    updatedAt = at,
                    deletedAt = null,
                    startAt = row.startAt,
                    plannedEndAt = row.plannedEndAt,
                    actualEndAt = row.actualEndAt,
                    status = row.status,
                    kind = row.kind,
                ),
            )
        }
        removed.mapNotNull { byId[it] }.forEach { stored ->
            val at = stamps.stamp(stored.updatedAt)
            db.fastLogDao().upsert(stored.copy(deletedAt = at, updatedAt = at))
        }
    }

    private suspend fun plan(): FastingPlan {
        val c = db.fastingConfigDao().all().firstOrNull { it.deletedAt == null } ?: return FastingPlan(FastingMode.OFF)
        return FastingPlan(c.mode, c.windowStartMin, c.windowEndMin, c.cutoffMin)
    }

    private fun FastLogEntity.toRow() = FastRow(id, kind, startAt, plannedEndAt, actualEndAt, status)

    private companion object {
        /** Fasts that ended within the last two days can still be reopened by an Undo. */
        const val KEEP = 2 * 24 * 60 * 60_000L
    }
}
