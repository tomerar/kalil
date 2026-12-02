package app.kalil.core.reminders

import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType

/** Quiet hours as minutes of day; may wrap midnight (22:30–07:00). */
data class QuietHours(val startMin: Int, val endMin: Int) {
    fun contains(minuteOfDay: Int): Boolean {
        val m = Math.floorMod(minuteOfDay, DAY)
        return if (startMin <= endMin) m in startMin until endMin else m >= startMin || m < endMin
    }

    private companion object {
        const val DAY = 24 * 60
    }
}

data class MealWindow(val slot: MealSlot, val startMin: Int, val endMin: Int)

/** When a reminder type may fire (stored as reminder_config.scheduleJson). */
sealed interface ReminderSchedule {
    /** Every [everyMin] minutes from [startMin] to [endMin] (water, walks). */
    data class Interval(val everyMin: Int, val startMin: Int, val endMin: Int) : ReminderSchedule

    /** Once a day at [atMin] (weigh-in, workout). */
    data class Daily(val atMin: Int) : ReminderSchedule

    /** [ReminderRules.MEAL_GRACE_MIN] after each meal window ends (log reminder). */
    data class Meals(val windows: List<MealWindow>) : ReminderSchedule
}

/** Next firing: minute of day (≥ 1440 = tomorrow) and, for meal reminders, which meal. */
data class Fire(val minute: Int, val slot: MealSlot? = null)

/** What the day looks like when a reminder is about to show. */
data class DayFacts(
    val waterMl: Int,
    val waterGoalMl: Int,
    val loggedSlots: Set<MealSlot>,
    val weighedToday: Boolean,
)

/**
 * Habit reminder rules (US3, FR-020…FR-022), deterministic and pure: when the next reminder
 * fires (quiet hours skipped) and whether it is still worth showing at that moment.
 */
object ReminderRules {
    const val MEAL_GRACE_MIN = 45
    const val MISSED_GRACE_MIN = 15
    private const val MINUTE_MILLIS = 60_000L
    private const val DAY = 24 * 60

    /** Next fire strictly after [nowMin] within the next 24 h, or null if every slot is in quiet hours. */
    fun next(schedule: ReminderSchedule, nowMin: Int, quiet: QuietHours): Fire? =
        candidates(schedule).flatMap { listOf(it, it.copy(minute = it.minute + DAY)) }
            .filter { it.minute > nowMin && it.minute <= nowMin + DAY && !quiet.contains(it.minute) }
            .minByOrNull { it.minute }

    /** Still relevant right now? (water goal not met, meal not logged, no weight today). */
    fun shouldShow(type: ReminderType, slot: MealSlot?, facts: DayFacts): Boolean = when (type) {
        ReminderType.WATER -> facts.waterMl < facts.waterGoalMl
        ReminderType.MEAL -> slot != null && slot !in facts.loggedSlots
        ReminderType.WEIGH_IN -> !facts.weighedToday
        ReminderType.WORKOUT, ReminderType.WALK -> true
        // A-9: close-day is re-checked by its own planner (`CloseDay`), never by this rule.
        ReminderType.CLOSE_DAY -> true
    }

    /**
     * DR-06 (FR-020): are today's [steps] keeping pace with [goal] at [nowMin]? The goal is spread evenly over
     * the waking day — from the end of [quiet] hours to their start (the whole day without quiet hours).
     * Before the waking day nothing is expected yet; after it, the whole goal. On track → no walk reminder.
     */
    fun stepsOnTrack(steps: Int, goal: Int, nowMin: Int, quiet: QuietHours): Boolean {
        if (steps >= goal) return true
        val length = Math.floorMod(quiet.startMin - quiet.endMin, DAY).let { if (it == 0) DAY else it }
        val elapsed = Math.floorMod(nowMin - quiet.endMin, DAY).coerceAtMost(length)
        return steps.toLong() * length >= goal.toLong() * elapsed
    }

    /** Snoozed reminder returns after [snoozeMin], or when quiet hours end. */
    fun snoozeUntil(nowMin: Int, snoozeMin: Int, quiet: QuietHours): Int {
        val at = nowMin + snoozeMin
        if (!quiet.contains(at)) return at
        val end = if (Math.floorMod(at, DAY) >= quiet.endMin) quiet.endMin + DAY else quiet.endMin
        return at - Math.floorMod(at, DAY) + end
    }

    /** Every firing time falls in quiet hours → this reminder can never show (the settings explain it). */
    fun inQuiet(schedule: ReminderSchedule, quiet: QuietHours): Boolean =
        candidates(schedule).let { c -> c.isNotEmpty() && c.all { quiet.contains(it.minute) } }

    /** The weigh-in time 1.0–1.4.3 shipped; a stored time equal to it is treated as never touched (T496). */
    const val WEIGH_IN_DEFAULT_MIN = 7 * 60 + 30

    /** T496 (owner 2026-11-30): the untouched weigh-in rings this long after quiet hours end. */
    const val WEIGH_IN_AFTER_QUIET_MIN = 15

    /** T496: any weigh-in time other than the shipped default is one he chose (no schema change: D-58). */
    fun weighInChosen(stored: ReminderSchedule.Daily): Boolean = stored.atMin != WEIGH_IN_DEFAULT_MIN

    /**
     * T496 (owner 2026-11-30): the weigh-in follows the wake-up time. The untouched default that falls inside the
     * [quiet] hours rings [WEIGH_IN_AFTER_QUIET_MIN] min after they end; a time he [chosen] stays (Settings warns).
     */
    fun effectiveWeighIn(
        stored: ReminderSchedule.Daily,
        quiet: QuietHours,
        chosen: Boolean = weighInChosen(stored),
    ): ReminderSchedule.Daily = if (chosen || !quiet.contains(stored.atMin)) {
        stored
    } else {
        ReminderSchedule.Daily(Math.floorMod(quiet.endMin + WEIGH_IN_AFTER_QUIET_MIN, DAY))
    }

    /** T065: the alarm was due more than [MISSED_GRACE_MIN] ago and never fired → battery optimisation. */
    fun missed(scheduledAt: Long?, firedAt: Long?, now: Long): Boolean =
        scheduledAt != null &&
            now - scheduledAt > MISSED_GRACE_MIN * MINUTE_MILLIS &&
            (firedAt == null || firedAt < scheduledAt)

    private fun candidates(s: ReminderSchedule): List<Fire> = when (s) {
        is ReminderSchedule.Interval -> {
            // An end before the start means the window runs past midnight (20:00–00:30).
            val end = if (s.endMin < s.startMin) s.endMin + DAY else s.endMin
            if (s.everyMin <= 0) emptyList() else (s.startMin..end step s.everyMin).map { Fire(Math.floorMod(it, DAY)) }
        }

        is ReminderSchedule.Daily -> listOf(Fire(s.atMin))
        is ReminderSchedule.Meals -> s.windows.map {
            // SM-T-15: a window ending after 23:15 reminds after midnight — tonight, not tomorrow night.
            Fire(Math.floorMod(it.endMin + MEAL_GRACE_MIN, DAY), it.slot)
        }
    }
}
