package app.kalil.core.habits

import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import java.time.ZoneId

/** How a fast in the history went (neutral words in the UI, Constitution IV). */
enum class FastResult { RUNNING, COMPLETED, BROKEN, ENDED }

/** One row of the fast history (DR-05): planned vs actual length. */
data class FastHistoryItem(
    val id: String,
    val kind: FastKind,
    val startAt: Long,
    val plannedMin: Int,
    val actualMin: Int,
    val outcome: FastResult,
    /** D-57: only a planned fast that was broken or ended early; never an EARLY one. */
    val countsAsFailure: Boolean,
)

/**
 * DR-05 (FR-034, US4 #6): the fast history and the fasting streak, from the saved fast log (pure, test-first).
 * Streaks forgive: an EARLY fast that was broken or ended never counts against it (D-57), and a running fast neither
 * counts nor breaks it.
 */
object FastHistory {
    private const val MINUTE = 60_000L
    const val DEFAULT_LIMIT = 30

    /** Newest first; at most [limit] fasts. */
    fun of(rows: List<FastRow>, plan: FastingPlan, zone: ZoneId, now: Long, limit: Int = DEFAULT_LIMIT) =
        rows.sortedByDescending { it.startAt }.take(limit).map { item(it, plan, zone, now) }

    /** Completed fasts in a row, newest first; a planned fast broken or ended early ends the streak. */
    fun streak(rows: List<FastRow>): Int {
        var count = 0
        for (row in rows.sortedByDescending { it.startAt }) {
            when {
                row.status == FastStatus.ACTIVE -> Unit
                FastLog.countsAsFailure(row) -> return count
                row.status == FastStatus.COMPLETED -> count++
            }
        }
        return count
    }

    private fun item(row: FastRow, plan: FastingPlan, zone: ZoneId, now: Long): FastHistoryItem {
        val state = row.state
        // A hand end overwrote the planned end (FastLog encoding): the plan's next opening is what was planned.
        val plannedEnd = if (state is FastLogState.EndedByHand) {
            FastLog.nextOpening(plan, row.startAt, zone) ?: row.plannedEndAt
        } else {
            row.plannedEndAt
        }
        val end = when (state) {
            FastLogState.Active -> minOf(now, row.plannedEndAt)
            else -> row.actualEndAt ?: row.plannedEndAt
        }
        val outcome = when (state) {
            FastLogState.Active -> FastResult.RUNNING
            is FastLogState.Completed -> FastResult.COMPLETED
            is FastLogState.BrokenByFood -> FastResult.BROKEN
            is FastLogState.EndedByHand -> FastResult.ENDED
        }
        return FastHistoryItem(
            id = row.id,
            kind = row.kind,
            startAt = row.startAt,
            plannedMin = minutes(row.startAt, plannedEnd),
            actualMin = minutes(row.startAt, end),
            outcome = outcome,
            countsAsFailure = FastLog.countsAsFailure(row),
        )
    }

    private fun minutes(from: Long, to: Long): Int = ((to - from).coerceAtLeast(0) / MINUTE).toInt()
}
