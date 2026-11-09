package app.kalil.data.repo

import app.kalil.core.habits.FastFood
import app.kalil.core.habits.FastLog
import app.kalil.core.habits.FastLogInput
import app.kalil.core.habits.FastLogState
import app.kalil.core.habits.FastRow
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.FastLogEntity
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * B9: food and drinks under this many kcal don't break a fast. T445 reads the `fastBreakKcal` DataStore key here;
 * until that key exists, [FastLog.DEFAULT_BREAK_KCAL]. Read before a food-write transaction starts (B5).
 */
open class FastBreakThreshold
    @Inject
    constructor() {
        open suspend fun kcal(): Int = FastLog.DEFAULT_BREAK_KCAL
    }

/**
 * The fast-recompute step of every food write (B4, B5; SM-T-02): called inside the food-write transaction, it maps
 * the saved state to the pure `:core` [FastLog.recompute] and writes its changes with the [WriteClock]. Removing the
 * breaking meal (Undo, delete) reopens the fast; logging one breaks it — whatever screen wrote the food.
 */
internal class FoodFastStep(
    private val db: KalilDatabase,
    private val clock: DayClock,
    private val stamps: WriteClock,
) {
    suspend fun run(fastBreakKcal: Int) {
        val nowMs = clock.nowMillis()
        val plan = plan()
        // Only fasts that may still change: history stays as it was decided (no food query reaches that far back).
        val live = db.fastLogDao().all().filter {
            it.deletedAt == null && (it.status == FastStatus.ACTIVE || it.plannedEndAt > nowMs - KEEP)
        }
        if (live.isEmpty() && plan.mode != FastingMode.INTERMITTENT) return
        val since = minOf(live.minOfOrNull { it.startAt } ?: nowMs, nowMs - KEEP)
        val foods = db.foodEntryDao().kcalSince(since).map { FastFood(it.loggedAt, it.kcal.roundToInt()) }
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), clock.zone())
        // 1.3 stored "End fast" like a meal (BROKEN_EARLY at that moment). A food-broken fast ends where some entry —
        // live or deleted — was eaten; one that ends where none was is a hand end and is passed as one, so it is never
        // reopened. (T445 re-encodes these rows once; until then nothing is written for them.)
        val eaten = db.foodEntryDao().loggedTimesSince(since).toSet()
        val rows = live.map { it.toRow() }.map { r ->
            val end = r.actualEndAt
            if (r.state is FastLogState.BrokenByFood && end != null && end !in eaten) r.copy(plannedEndAt = end) else r
        }
        val changes = FastLog.recompute(FastLogInput(rows, foods, plan, fastBreakKcal), now)
        if (changes.isEmpty) return
        val byId = db.fastLogDao().all().associateBy { it.id }
        changes.upserts.forEach { row ->
            val old = byId[row.id]
            val at = stamps.stamp(old?.updatedAt ?: Long.MIN_VALUE)
            db.fastLogDao().upsert(
                FastLogEntity(
                    id = row.id,
                    createdAt = old?.createdAt ?: nowMs,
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
        changes.removedIds.mapNotNull { byId[it] }.forEach { old ->
            val at = stamps.stamp(old.updatedAt)
            db.fastLogDao().upsert(old.copy(deletedAt = at, updatedAt = at))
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
