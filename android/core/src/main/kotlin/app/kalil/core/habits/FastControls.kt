package app.kalil.core.habits

import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode

/**
 * 003 T319 (U-D-18): the owner can start tonight's fast early or end a fast early from the Today card. The plan
 * still decides the usual times; a manual action only changes the current fast. Intermittent plans only (a cut-off
 * kitchen has no fast to start or end).
 */
object FastControls {
    private const val DAY = 24 * 60

    sealed interface Manual {
        /** A fast he started from Today [minutesAgo] minutes ago, before the eating window closed. */
        data class StartedEarly(val minutesAgo: Int) : Manual

        /** The current fast was ended early (End fast, or a meal inside it). */
        data object EndedEarly : Manual
    }

    enum class Button { START, END }

    fun state(plan: FastingPlan, minuteOfDay: Int, manual: Manual?): FastState {
        val planned = FastingStateMachine.state(plan, minuteOfDay)
        if (manual == null || plan.mode != FastingMode.INTERMITTENT) return planned
        val end = plan.windowEndMin ?: return planned
        return when {
            manual is Manual.StartedEarly ->
                FastState.Fasting(opensInMin = minutesUntilOpen(plan, minuteOfDay), fastedMin = manual.minutesAgo)
            planned is FastState.Fasting -> FastState.Eating(closesInMin = Math.floorMod(end - minuteOfDay, DAY))
            else -> planned
        }
    }

    /**
     * What the owner did to the current fast, from the saved fast log (T445; SM-T-08: real instants, never
     * "now − minutes"): a running fast counts from its stored start; a fast that ended (food or End fast) inside
     * tonight's planned window means that window shows as eating again. Null = the plan decides.
     */
    fun manualOf(rows: List<FastRow>, plan: FastingPlan, now: java.time.ZonedDateTime): Manual? {
        val nowMs = now.toInstant().toEpochMilli()
        rows.firstOrNull { it.state == FastLogState.Active && it.startAt <= nowMs }?.let {
            return Manual.StartedEarly(((nowMs - it.startAt) / MINUTE_MS).toInt())
        }
        val window = FastLog.plannedWindow(plan, now)?.takeIf { nowMs < it.endAt } ?: return null
        val ended = rows.any {
            val end = it.actualEndAt ?: return@any false
            val stopped = it.state is FastLogState.BrokenByFood || it.state is FastLogState.EndedByHand
            stopped && it.startAt < window.endAt && end > window.startAt && end <= nowMs
        }
        return if (ended) Manual.EndedEarly else null
    }

    /** SM-T-13: a fast he started by hand (EARLY) is running → "window closes soon" has nothing to say. */
    fun earlyFastRunning(rows: List<FastRow>): Boolean =
        rows.any { it.kind == FastKind.EARLY && it.status == FastStatus.ACTIVE }

    /** DR-33: a picked clock time as the latest instant at or before [now] (today, else yesterday), zoned (B18). */
    fun latestAt(minuteOfDay: Int, now: java.time.ZonedDateTime): Long {
        val minute = Math.floorMod(minuteOfDay, DAY)

        fun on(day: java.time.LocalDate) = java.time.ZonedDateTime.ofLocal(
            day.atTime(minute / HOUR, minute % HOUR),
            now.zone,
            null,
        ).toInstant().toEpochMilli()
        val today = on(now.toLocalDate())
        return if (today <= now.toInstant().toEpochMilli()) today else on(now.toLocalDate().minusDays(1))
    }

    private const val MINUTE_MS = 60_000L
    private const val HOUR = 60

    /** Minutes from [minuteOfDay] to the next eating-window opening (always ahead, never 0). */
    fun minutesUntilOpen(plan: FastingPlan, minuteOfDay: Int): Int {
        val start = plan.windowStartMin ?: return 0
        return Math.floorMod(start - minuteOfDay - 1, DAY) + 1
    }

    fun button(state: FastState): Button? = when (state) {
        is FastState.Eating -> Button.START
        is FastState.Fasting -> Button.END
        else -> null
    }
}
