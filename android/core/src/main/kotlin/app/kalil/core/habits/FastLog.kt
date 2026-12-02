package app.kalil.core.habits

import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

/**
 * One live `fast_log` row (004 T430, D-54). Times are instants (epoch millis); tombstoned rows are not passed in.
 *
 * Encoding in the existing columns: a fast ended by hand ("End fast") is BROKEN_EARLY with
 * `actualEndAt == plannedEndAt` (the owner closed the window); a fast broken by food has `actualEndAt < plannedEndAt`
 * (the food's loggedAt lies inside the window). So the two are told apart without a new column.
 */
data class FastRow(
    val id: String,
    val kind: FastKind,
    val startAt: Long,
    val plannedEndAt: Long,
    val actualEndAt: Long? = null,
    val status: FastStatus = FastStatus.ACTIVE,
) {
    val state: FastLogState get() = FastLogState.of(this)

    /** When the fast stops covering time: its planned end while running, else its actual end. */
    internal val coversUntil: Long
        get() = if (status == FastStatus.ACTIVE) plannedEndAt else actualEndAt ?: plannedEndAt
}

/** The lifecycle of a persisted fast (B11: [FastState] stays the derived display state). */
sealed interface FastLogState {
    data object Active : FastLogState

    /** Reached its planned end with no breaking food. */
    data class Completed(val at: Long) : FastLogState

    /** The earliest breaking food inside the window (G15). Removing that food reopens the fast (SM-T-02). */
    data class BrokenByFood(val at: Long) : FastLogState

    /** "End fast" from Today or the notification. Final: food changes never reopen it. */
    data class EndedByHand(val at: Long) : FastLogState

    companion object {
        fun of(row: FastRow): FastLogState = when (row.status) {
            FastStatus.ACTIVE -> Active
            FastStatus.COMPLETED -> Completed(row.actualEndAt ?: row.plannedEndAt)
            FastStatus.BROKEN_EARLY -> {
                val end = row.actualEndAt
                if (end == null || end >= row.plannedEndAt) EndedByHand(end ?: row.plannedEndAt) else BrokenByFood(end)
            }
        }
    }
}

/**
 * A live food entry: when it is logged and its kcal (linked drinks included). [unknownKcal] = a photo still waiting for
 * details (008 A-1): it is food, above any threshold, until its real kcal are known.
 */
data class FastFood(val loggedAt: Long, val kcal: Int, val unknownKcal: Boolean = false)

/** Saved state for [FastLog.recompute]: live fast rows, live food entries around them, the plan and the threshold. */
data class FastLogInput(
    val rows: List<FastRow>,
    val foods: List<FastFood>,
    val plan: FastingPlan,
    val fastBreakKcal: Int = FastLog.DEFAULT_BREAK_KCAL,
)

/** What to write: rows to upsert (new or changed) and rows to soft-delete. */
data class FastLogChanges(val upserts: List<FastRow> = emptyList(), val removedIds: List<String> = emptyList()) {
    val isEmpty: Boolean get() = upserts.isEmpty() && removedIds.isEmpty()

    /** The rows after writing these changes (upsert by id). */
    fun applyTo(rows: List<FastRow>): List<FastRow> {
        val byId = LinkedHashMap<String, FastRow>()
        rows.forEach { byId[it.id] = it }
        removedIds.forEach { byId.remove(it) }
        upserts.forEach { byId[it.id] = it }
        return byId.values.toList()
    }
}

/** A planned fast: from the eating window's close to its next opening, as instants. */
data class FastWindow(val startAt: Long, val endAt: Long)

/**
 * The fast log's transitions (004 T430; SM-T-01, T-02, T-08, T-09; D-55, D-57, G15). Pure and deterministic: the app
 * calls [recompute] inside every food-write transaction and on every trigger (B5), [startEarly] / [endNow] for the
 * buttons. Windows are zoned instants from the plan's local times ([ZonedDateTime.ofLocal]: a gap moves forward, an
 * overlap takes the earlier offset, B18), never "now − minutes".
 */
object FastLog {
    /** "Food and drinks up to 20 kcal don't break the fast" (B9, G15); 0 = strict (anything with calories). */
    const val DEFAULT_BREAK_KCAL = 20
    private const val MINUTES_PER_HOUR = 60
    private const val LOOKAHEAD_DAYS = 2L

    /** D4-01 (G15): a food breaks a fast only when it has MORE than [fastBreakKcal] (0 = any kcal > 0 breaks it). */
    fun breaks(kcal: Int, fastBreakKcal: Int): Boolean = kcal > fastBreakKcal

    /** The same rule for an entry: a photo waiting for details always breaks (008 A-1). */
    fun breaks(food: FastFood, fastBreakKcal: Int): Boolean = food.unknownKcal || breaks(food.kcal, fastBreakKcal)

    /** Deterministic id: two writers recomputing the same night write the same row (SM-T-01). */
    fun idFor(kind: FastKind, startAt: Long): String =
        UUID.nameUUIDFromBytes("kalil-fast:${kind.name}:$startAt".toByteArray()).toString()

    /**
     * The new rows and changes from saved state. Idempotent: the same input gives the same output, and recomputing
     * the written result gives no changes. Covers plan start, completion, breaking food logged/removed (reopen),
     * plan change, merge of two ACTIVE rows (≤ 1 ACTIVE) and D-55 (early vs planned).
     */
    fun recompute(input: FastLogInput, now: ZonedDateTime): FastLogChanges {
        val nowMs = now.toInstant().toEpochMilli()
        val on = isOn(input.plan)
        val evaluated = input.rows.map { evaluate(it, input, now) }
        // Plan off or cut-off: an unfinished fast is just removed (review M4); finished ones stay history.
        val dropped = if (on) emptyList() else evaluated.filter { it.status == FastStatus.ACTIVE }
        val (kept, merged) = mergeActive(evaluated - dropped.toSet(), input, nowMs)
        val created = if (on) createPlanned(kept, input, now) else null
        val result = kept + listOfNotNull(created)
        val before = input.rows.associateBy { it.id }
        return FastLogChanges(
            upserts = result.filter { before[it.id] != it },
            removedIds = (dropped + merged).map { it.id },
        )
    }

    /**
     * "Start fast" (D-55): a new EARLY fast from [now] to the plan's next opening. Null when the plan has no fast
     * or a fast is already running (SM-T-01). Also allowed after a broken planned fast (G15). Call on recomputed rows.
     */
    fun startEarly(rows: List<FastRow>, plan: FastingPlan, now: ZonedDateTime): FastRow? {
        if (!isOn(plan) || rows.any { it.status == FastStatus.ACTIVE }) return null
        val nowMs = now.toInstant().toEpochMilli()
        val end = nextOpening(plan, nowMs, now.zone) ?: return null
        return FastRow(idFor(FastKind.EARLY, nowMs), FastKind.EARLY, nowMs, end)
    }

    /** "End fast": the running fast becomes [FastLogState.EndedByHand] at [now]. Null when nothing is running. */
    fun endNow(rows: List<FastRow>, now: Long): FastRow? {
        val active = rows.firstOrNull { it.status == FastStatus.ACTIVE } ?: return null
        if (now >= active.plannedEndAt) return null
        val end = maxOf(now, active.startAt)
        return active.copy(plannedEndAt = end, actualEndAt = end, status = FastStatus.BROKEN_EARLY)
    }

    /**
     * DR-33: the owner corrects when a fast started ([startAt]) or ended ([endAt], a hand end there). Both must lie
     * in the past and keep start < end. Null when the row is unknown, the edit is impossible or changes nothing.
     * Call [recompute] after writing it (food may break or reopen the fast at its new times).
     */
    fun editTimes(rows: List<FastRow>, id: String, startAt: Long?, endAt: Long?, now: Long): FastRow? {
        val row = rows.firstOrNull { it.id == id } ?: return null
        val start = startAt ?: row.startAt
        val ended = endAt ?: row.actualEndAt?.takeIf { row.status != FastStatus.ACTIVE }
        val valid = start <= now &&
            (ended == null || ended in (start + 1)..now) &&
            (ended != null || start < row.plannedEndAt)
        if (!valid) return null
        val edited = if (endAt == null) {
            row.copy(startAt = start)
        } else {
            row.copy(startAt = start, plannedEndAt = endAt, actualEndAt = endAt, status = FastStatus.BROKEN_EARLY)
        }
        return edited.takeIf { it != row }
    }

    /** D-57 / G15: only a planned fast that was broken or ended early counts as a failure, never an EARLY one. */
    fun countsAsFailure(row: FastRow): Boolean = row.kind == FastKind.PLANNED &&
        (row.state is FastLogState.BrokenByFood || row.state is FastLogState.EndedByHand)

    /**
     * One-time upgrade from 1.3, where "End fast" and a meal were both stored as BROKEN_EARLY at that moment: a row
     * with no food at all at its end was ended by hand → re-encoded so [recompute] never reopens it.
     */
    fun markLegacyHandEnds(rows: List<FastRow>, foods: List<FastFood>): List<FastRow> {
        val foodTimes = foods.map { it.loggedAt }.toSet()
        return rows.filter { it.state is FastLogState.BrokenByFood && it.actualEndAt !in foodTimes }
            .map { it.copy(plannedEndAt = it.actualEndAt ?: it.plannedEndAt) }
    }

    /** The latest planned fast that started at or before [now]; it may already be over. Null without a plan. */
    fun plannedWindow(plan: FastingPlan, now: ZonedDateTime): FastWindow? {
        if (!isOn(plan)) return null
        val nowMs = now.toInstant().toEpochMilli()
        val today = now.toLocalDate()
        return listOf(today, today.minusDays(1))
            .mapNotNull { windowClosingOn(plan, it, now.zone) }
            .filter { it.startAt <= nowMs }
            .maxByOrNull { it.startAt }
    }

    /** The first eating-window opening strictly after [after], in [zone]. */
    fun nextOpening(plan: FastingPlan, after: Long, zone: ZoneId): Long? {
        val open = plan.windowStartMin ?: return null
        if (!isOn(plan)) return null
        val first = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        return (0..LOOKAHEAD_DAYS).map { at(first.plusDays(it), open, zone) }.firstOrNull { it > after }
    }

    private fun windowClosingOn(plan: FastingPlan, day: LocalDate, zone: ZoneId): FastWindow? {
        val close = plan.windowEndMin ?: return null
        val open = plan.windowStartMin ?: return null
        val openDay = if (open > close) day else day.plusDays(1)
        return FastWindow(at(day, close, zone), at(openDay, open, zone))
    }

    private fun at(day: LocalDate, minuteOfDay: Int, zone: ZoneId): Long =
        ZonedDateTime.ofLocal(
            day.atTime(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR),
            zone,
            null,
        ).toInstant().toEpochMilli()

    private fun isOn(plan: FastingPlan): Boolean {
        val open = plan.windowStartMin ?: return false
        val close = plan.windowEndMin ?: return false
        return plan.mode == FastingMode.INTERMITTENT && open != close
    }

    /**
     * A fast still due keeps following the plan in the current zone (time-zone jump, plan change, D-55 extension of
     * an early fast); then food decides broken / active / completed. A fast ended by hand never changes.
     */
    private fun evaluate(row: FastRow, input: FastLogInput, now: ZonedDateTime): FastRow {
        if (row.state is FastLogState.EndedByHand) return row
        val nowMs = now.toInstant().toEpochMilli()
        val end = if (row.plannedEndAt > nowMs && isOn(input.plan)) {
            nextOpening(input.plan, row.startAt, now.zone) ?: row.plannedEndAt
        } else {
            row.plannedEndAt
        }
        return settle(row.copy(plannedEndAt = end), input, nowMs)
    }

    /**
     * G15: broken iff a live food above the threshold (kcal > fastBreakKcal, CR2-07), already logged, lies in
     * [startAt, plannedEndAt); else reopen.
     */
    private fun settle(row: FastRow, input: FastLogInput, nowMs: Long): FastRow {
        val breaking = input.foods
            .filter { breaks(it, input.fastBreakKcal) && it.loggedAt <= nowMs }
            .map { it.loggedAt }
            .filter { it >= row.startAt && it < row.plannedEndAt }
            .minOrNull()
        return when {
            breaking != null -> row.copy(actualEndAt = breaking, status = FastStatus.BROKEN_EARLY)
            nowMs < row.plannedEndAt -> row.copy(actualEndAt = null, status = FastStatus.ACTIVE)
            else -> row.copy(actualEndAt = row.plannedEndAt, status = FastStatus.COMPLETED)
        }
    }

    /** ≤ 1 ACTIVE: several running fasts become one from the earliest start (G15). Returns (kept, merged away). */
    private fun mergeActive(
        rows: List<FastRow>,
        input: FastLogInput,
        nowMs: Long,
    ): Pair<List<FastRow>, List<FastRow>> {
        val active = rows.filter { it.status == FastStatus.ACTIVE }.sortedWith(compareBy({ it.startAt }, { it.id }))
        if (active.size <= 1) return rows to emptyList()
        val survivor = settle(active.first().copy(plannedEndAt = active.maxOf { it.plannedEndAt }), input, nowMs)
        val merged = active.drop(1)
        val kept = rows.filterNot { it in merged }.map { if (it.id == survivor.id) survivor else it }
        return kept to merged
    }

    /** Plan start: tonight's PLANNED fast, unless a fast already covers part of it (one per night, D-55). */
    private fun createPlanned(rows: List<FastRow>, input: FastLogInput, now: ZonedDateTime): FastRow? {
        val nowMs = now.toInstant().toEpochMilli()
        val window = plannedWindow(input.plan, now)?.takeIf { nowMs < it.endAt } ?: return null
        if (rows.any { it.startAt < window.endAt && it.coversUntil > window.startAt }) return null
        val row = FastRow(idFor(FastKind.PLANNED, window.startAt), FastKind.PLANNED, window.startAt, window.endAt)
        return settle(row, input, nowMs)
    }
}
