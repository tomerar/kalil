package app.kalil.core.reminders

import app.kalil.core.model.MealSlot

/**
 * 003 FR-E01 (U-O-03): meal windows worked out from wake-up and bedtime, so the owner never has to compute
 * them. Works in "minutes since wake" so night shifts behave like any other day; times land on the quarter hour.
 * - breakfast: wake + 30 min … + 2 h
 * - lunch: around 12:30–14:00, at least 3 h after breakfast starts
 * - dinner: around 19:00–20:30, ending at least 30 min before quiet hours start
 * - snack: midway between lunch and dinner (30 min right after lunch on a short day)
 */
object MealPlanSuggester {
    private const val DAY = 24 * 60
    private const val QUARTER = 15
    private const val BREAKFAST_AFTER_WAKE = 30
    private const val BREAKFAST_LEN = 90
    private const val LUNCH_ANCHOR = 12 * 60 + 30
    private const val LUNCH_MIN_GAP = 3 * 60
    private const val LUNCH_MAX_GAP = 5 * 60
    private const val LUNCH_LEN = 90
    private const val DINNER_END_ANCHOR = 20 * 60 + 30
    private const val DINNER_MIN_GAP = 4 * 60
    private const val DINNER_LEN = 90
    private const val BEFORE_QUIET = 30
    private const val WIND_DOWN = 30
    private const val SNACK_HALF = 30
    private const val SNACK_MIN_ROOM = 90
    private const val SNACK_MIN = 30

    fun suggest(wakeMin: Int, sleepMin: Int): List<MealWindow> {
        val awake = Math.floorMod(sleepMin - wakeMin, DAY)

        fun since(clock: Int) = Math.floorMod(clock - wakeMin, DAY)

        fun clock(sinceWake: Int) = Math.floorMod(wakeMin + sinceWake, DAY)

        // Round on the clock (06:50 wake → breakfast 07:30), working in minutes since wake.
        val offset = Math.floorMod(wakeMin, QUARTER)

        fun up(m: Int) = Math.floorDiv(m + offset + QUARTER - 1, QUARTER) * QUARTER - offset

        fun down(m: Int) = Math.floorDiv(m + offset, QUARTER) * QUARTER - offset

        val bStart = up(BREAKFAST_AFTER_WAKE)
        val bEnd = bStart + BREAKFAST_LEN
        val latest = down(awake - WIND_DOWN - BEFORE_QUIET) // dinner ends ≥ 30 min before quiet hours
        // Short days: lunch moves earlier so a snack and a full dinner still fit before quiet hours (review M3).
        val lunchLatest = down(latest - DINNER_LEN - SNACK_MIN - LUNCH_LEN)
        val lStart = up(
            since(LUNCH_ANCHOR).coerceIn(
                bStart + LUNCH_MIN_GAP,
                maxOf(
                    bStart + LUNCH_MIN_GAP,
                    minOf(
                        bStart + LUNCH_MAX_GAP,
                        lunchLatest,
                    ),
                ),
            ),
        )
        val lEnd = lStart + LUNCH_LEN
        val dEnd = down(since(DINNER_END_ANCHOR).coerceIn(minOf(lEnd + DINNER_MIN_GAP, latest), latest))
        val dStart = maxOf(dEnd - DINNER_LEN, lEnd + SNACK_MIN)
        // Always a snack (review M4: a "fix" for it must exist): an hour midway when there's room, else 30 min.
        val room = dStart - lEnd
        val (sStart, sEnd) = if (room >= SNACK_MIN_ROOM) {
            val mid = down((lEnd + dStart) / 2)
            (mid - SNACK_HALF) to (mid + SNACK_HALF)
        } else {
            lEnd to lEnd + SNACK_MIN
        }
        val meals = listOf(
            MealWindow(MealSlot.BREAKFAST, clock(bStart), clock(bEnd)),
            MealWindow(MealSlot.LUNCH, clock(lStart), clock(lEnd)),
            MealWindow(MealSlot.SNACK, clock(sStart), clock(sEnd)),
            MealWindow(MealSlot.DINNER, clock(dStart), clock(dEnd)),
        )
        return meals
    }

    /** The suggested window for one meal. */
    fun windowFor(slot: MealSlot, wakeMin: Int, sleepMin: Int): MealWindow? =
        suggest(wakeMin, sleepMin).firstOrNull { it.slot == slot }
}
