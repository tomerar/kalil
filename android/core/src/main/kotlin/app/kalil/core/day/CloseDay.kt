package app.kalil.core.day

import app.kalil.core.food.search.UsualPick
import app.kalil.core.habits.WindowSpec
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.core.reminders.QuietHours

/** One of yesterday's live entries in a slot, for „כמו אתמול“ (FR-E07). */
data class YesterdayEntry(val kcal: Int, val source: FoodSource, val aiStatus: AiStatus)

/** The first row of Add food's section 1 for a slot and day (FR-E07, P11). */
sealed interface KnownMeal {
    /** „כמו אתמול · 520“: yesterday's counted, non-estimate entries in that slot. */
    data class Yesterday(val kcal: Int) : KnownMeal

    /** „כמו בדרך כלל: …“: his own top usual pick at the window's middle. */
    data class Usual(val foodId: String) : KnownMeal
}

/** The notification's actions, in the order Android shows them (FR-E10). */
enum class CloseDayAction { KNOWN, ESTIMATE_REGULAR, SKIP_ONE, OPEN_SHEET, SKIP_ALL, LATER }

/** What the close-day notification says: „חסר: צהריים, ערב · תמונה אחת ממתינה“ and its actions. */
data class CloseDayNote(val open: List<MealSlot>, val photos: Int, val actions: List<CloseDayAction>)

/**
 * 008 FR-E01, FR-E07, FR-E10, FR-E11 (D-74): the evening check, pure. The open list itself is [DayState.of]
 * (`DayReading.open`, pending photos in `pendingPhotos`).
 */
object CloseDay {
    const val DEFAULT_MIN = 21 * 60
    const val LEAD_MIN = 30
    const val ABSORB_MIN = 60
    private const val HOUR = 60
    const val LATER_MIN = 30
    private const val DAY = 24 * 60
    private val COUNTED = setOf(AiStatus.NONE, AiStatus.CONFIRMED)

    /**
     * When it really rings (G8-18, its own rule): the setting, or 30 min before quiet hours start when the setting
     * falls inside them.
     */
    fun fireMinute(settingMin: Int, quiet: QuietHours): Int =
        if (quiet.contains(settingMin)) Math.floorMod(quiet.startMin - LEAD_MIN, DAY) else settingMin

    /**
     * A-6: while close-day is on ([closeDayMinute] = the minute it really rings, null = off), a MEAL reminder is not
     * armed when it fires at or after that minute − 60 and its window has started by that minute (so close-day lists
     * the meal). Minutes are compared from the logical day's start.
     */
    fun absorbs(mealFireMin: Int, windowStartMin: Int, closeDayMinute: Int?, dayStartHour: Int = 4): Boolean {
        if (closeDayMinute == null) return false
        val start = dayStartHour * HOUR

        fun rel(m: Int) = Math.floorMod(m - start, DAY)
        return rel(mealFireMin) >= rel(closeDayMinute) - ABSORB_MIN && rel(windowStartMin) <= rel(closeDayMinute)
    }

    /** FR-E07: yesterday's counted, non-estimate entries first; else his own top usual pick; never a bank basic. */
    fun knownMeal(yesterday: List<YesterdayEntry>, usual: List<UsualPick>): KnownMeal? {
        val real = yesterday.filter { it.source != FoodSource.ESTIMATE && it.aiStatus in COUNTED }
        if (real.isNotEmpty()) return KnownMeal.Yesterday(real.sumOf { it.kcal })
        return usual.filterIsInstance<UsualPick.Food>().firstOrNull()?.let { KnownMeal.Usual(it.foodId) }
    }

    /** FR-E10 (re-checked when it fires): nothing open and no photos, or a state → nothing posted. */
    fun notification(open: List<MealSlot>, photos: Int, hasState: Boolean, known: KnownMeal?): CloseDayNote? {
        if (hasState || (open.isEmpty() && photos == 0)) return null
        val actions = if (open.size == 1 && photos == 0) {
            listOfNotNull(
                CloseDayAction.KNOWN.takeIf { known != null },
                CloseDayAction.ESTIMATE_REGULAR,
                CloseDayAction.SKIP_ONE,
            )
        } else {
            // T555 R5: „לא אכלתי יותר“ skips open meals — with only photos waiting there is nothing to skip.
            listOfNotNull(
                CloseDayAction.OPEN_SHEET,
                CloseDayAction.SKIP_ALL.takeIf { open.isNotEmpty() },
                CloseDayAction.LATER,
            )
        }
        return CloseDayNote(open, photos, actions)
    }

    /**
     * A-2: an evening answer for slot S on today sits in the middle of S's window, clamped to ≤ now ([nowMin] null =
     * an earlier day: no clamp). A window across midnight gives a minute ≥ 1440 (the next calendar day).
     */
    fun eatenAtMinute(window: WindowSpec, nowMin: Int?): Int {
        val length = Math.floorMod(window.endMin - window.startMin, DAY)
        val middle = window.startMin + length / 2
        return if (nowMin == null) middle else minOf(middle, nowMin)
    }
}
