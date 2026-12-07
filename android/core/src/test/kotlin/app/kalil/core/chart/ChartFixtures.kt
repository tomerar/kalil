package app.kalil.core.chart

import app.kalil.core.day.DayStateKind
import app.kalil.core.history.DayTotals
import java.time.LocalDate

/**
 * 014 T668: deterministic calorie histories for the chart tests — 60 days (a new user's first two months) and
 * 400 days (more than a year). Every FR-G03 day kind appears: logged days around a 1,950 target (some over it),
 * FASTED, PARTIAL and pending-photo days, unlogged gaps and today so far. Nothing random: the same input every run.
 */
object ChartFixtures {
    const val TARGET = 1950.0

    fun days60(today: LocalDate): Map<LocalDate, DayInput> = history(today, 60)

    fun days400(today: LocalDate): Map<LocalDate, DayInput> = history(today, 400)

    private fun history(today: LocalDate, days: Int): Map<LocalDate, DayInput> =
        (0 until days).associate { back ->
            val day = today.minusDays(back.toLong())
            day to DayInput.calories(totals(day, back), target(back))
        }

    /** A target change every 28 days, as the adaptive target does in steps. */
    private fun target(back: Int): Double = TARGET + (back / 28 % 3 - 1) * 50.0

    @Suppress("MagicNumber")
    private fun totals(day: LocalDate, back: Int): DayTotals? {
        val kcal = 1600 + (back * 137) % 800 // 1,600–2,399: some over the target
        return when {
            back == 0 -> DayTotals(day, 1100, 2, 2, false)
            back % 11 == 5 -> null // nothing logged
            back % 13 == 3 -> DayTotals(day, 0, 0, 0, false, state = DayStateKind.FASTED)
            back % 17 == 4 -> DayTotals(day, 900, 1, 1, false, state = DayStateKind.PARTIAL)
            back % 19 == 2 -> DayTotals(day, 700, 1, 2, false, pendingPhotos = 1)
            else -> DayTotals(day, kcal, 3, 3, false)
        }
    }
}
