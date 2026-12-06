package app.kalil.core.today

import app.kalil.core.day.DayReading
import app.kalil.core.habits.FastState
import app.kalil.core.habits.WindowSpec
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType

/** Calories for the day. Over target is reported as a positive overage, never as "negative left". */
data class Energy(val targetKcal: Int, val eatenKcal: Int, val remainingKcal: Int, val overKcal: Int) {
    /** Ring fill; > 1 means over target (drawn in the darker shade of the same color, never red). */
    val progress: Float get() = if (targetKcal > 0) eatenKcal.toFloat() / targetKcal else 0f
}

enum class SlotState { LOGGED, NOW, MISSED, UPCOMING }

/** A Claude message as Today's rules see it (DR-28, DR-B02). */
data class NoteRef(
    val id: String,
    val type: MessageType,
    val state: MessageState,
    val deliverAt: Long,
    val expiresAt: Long?,
    val title: String,
)

/** The non-meal sources of the NextActionCard (DR-B02): water pace, the fast, the latest unread Claude note. */
data class NextSources(
    val waterMl: Int = 0,
    val waterGoalMl: Int = 0,
    val fast: FastState = FastState.Off,
    val note: NoteRef? = null,
)

/**
 * The single most important suggestion on Today (ux-flows §2.3). Planned workouts and micro-workouts have
 * their own spotlight (TodayLayoutPolicy), so the card never repeats them.
 */
sealed interface NextAction {
    /** The eating window (or the cut-off) closes within half an hour. */
    data class FastClosesSoon(val minutes: Int, val cutOff: Boolean) : NextAction

    /** Water is more than two cups behind the day's pace. */
    data class DrinkWater(val ml: Int, val goalMl: Int) : NextAction

    /** The latest unread Claude NUDGE. */
    data class ClaudeNudge(val messageId: String, val title: String) : NextAction

    data object SnapFirstMeal : NextAction

    data class SnapMeal(val slot: MealSlot) : NextAction

    data class LogMissed(val slot: MealSlot) : NextAction

    /** 008 FR-E50: yesterday still has open meals or photos waiting — „אתמול חסר: ערב“ (+ „· 2 תמונות“). */
    data class Yesterday(val open: List<MealSlot>, val photos: Int) : NextAction

    /** 2 quiet days: "Sick, travelling or taking a break?" (002 US-D8 #1). */
    data object SuggestLifeMode : NextAction

    data object None : NextAction
}

/** Deterministic Today rules (Constitution II). */
object TodayRules {
    private const val CRAVING_FROM = 14 * 60
    private const val CRAVING_UNTIL = 4 * 60
    private const val FAST_HEADS_UP_MIN = 30
    private const val MINUTES = 60
    private const val YESTERDAY_UNTIL = 12 * 60

    /** Two 250 ml cups: a little behind is fine, the card only asks when it matters. */
    private const val PACE_SLACK_ML = 500

    fun energy(targetKcal: Int, eatenKcal: Int) = Energy(
        targetKcal = targetKcal,
        eatenKcal = eatenKcal,
        remainingKcal = (targetKcal - eatenKcal).coerceAtLeast(0),
        overKcal = (eatenKcal - targetKcal).coerceAtLeast(0),
    )

    fun slotState(window: WindowSpec, nowMin: Int, hasEntries: Boolean): SlotState = when {
        hasEntries -> SlotState.LOGGED
        nowMin > window.endMin -> SlotState.MISSED
        nowMin >= window.startMin -> SlotState.NOW
        else -> SlotState.UPCOMING
    }

    /**
     * Priority (ux-flows §2.3, DR-B02): the fast or cut-off closing soon → first meal of an empty day → open
     * window without food → latest missed window → water behind pace → the latest unread Claude NUDGE. A closed day
     * ([dayClosed], D-94) skips the fast and meal asks: its food is locked.
     */
    fun nextAction(
        windows: List<WindowSpec>,
        loggedSlots: Set<MealSlot>,
        nowMin: Int,
        anyEntryToday: Boolean,
        suggestLifeMode: Boolean = false,
        /** false in a life mode (FR-D09): no meal asks, the card stays calm. */
        mealNudges: Boolean = true,
        sources: NextSources = NextSources(),
        /** FR-E50: [yesterdayCard]'s answer — after a fast event, before any meal action; SuggestLifeMode wins. */
        yesterday: NextAction.Yesterday? = null,
        /**
         * D-94: the day has a state (complete, partial, fasted) — its food is locked, so no meal asks and no fasting
         * heads-up (both invite eating). F1-62 (D191-10): a life-mode suggestion is no meal ask — it stays.
         */
        dayClosed: Boolean = false,
    ): NextAction {
        if (!mealNudges) return NextAction.None
        val meal = mealAction(windows, loggedSlots, nowMin, anyEntryToday, suggestLifeMode)
            .takeUnless { dayClosed && it != NextAction.SuggestLifeMode }
            .let { if (it == NextAction.SuggestLifeMode) it else yesterday ?: it }
        val start = windows.minOfOrNull { it.startMin }
        val end = windows.maxOfOrNull { it.endMin }
        val thirsty = start != null &&
            end != null &&
            waterBehindPace(sources.waterMl, sources.waterGoalMl, nowMin, start, end)
        return fastEvent(sources.fast).takeUnless { dayClosed }
            ?: meal
            ?: NextAction.DrinkWater(sources.waterMl, sources.waterGoalMl).takeIf { thirsty }
            ?: sources.note?.takeIf { it.type == MessageType.NUDGE }?.let { NextAction.ClaudeNudge(it.id, it.title) }
            ?: NextAction.None
    }

    /**
     * FR-E50: the yesterday card — from the day start until 12:00, when yesterday ([reading], read with every window
     * started) has open meals or pending photos, no state, and he didn't say „לא עכשיו“ today.
     */
    fun yesterdayCard(
        reading: DayReading?,
        nowMin: Int,
        dismissed: Boolean,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): NextAction.Yesterday? = reading
        ?.takeIf { !dismissed && it.state == null && nowMin in dayStartHour * MINUTES until YESTERDAY_UNTIL }
        ?.takeIf { it.open.isNotEmpty() || it.pendingPhotos.isNotEmpty() }
        ?.let { NextAction.Yesterday(it.open, it.pendingPhotos.size) }

    private fun mealAction(
        windows: List<WindowSpec>,
        loggedSlots: Set<MealSlot>,
        nowMin: Int,
        anyEntryToday: Boolean,
        suggestLifeMode: Boolean,
    ): NextAction? {
        val states = windows.sortedBy { it.startMin }.map { it to slotState(it, nowMin, it.slot in loggedSlots) }
        val now = states.firstOrNull { it.second == SlotState.NOW }?.first?.slot
        val missed = states.lastOrNull { it.second == SlotState.MISSED }?.first?.slot
        return when {
            !anyEntryToday && suggestLifeMode -> NextAction.SuggestLifeMode
            !anyEntryToday -> NextAction.SnapFirstMeal
            now != null -> NextAction.SnapMeal(now)
            missed != null -> NextAction.LogMissed(missed)
            else -> null
        }
    }

    private fun fastEvent(fast: FastState): NextAction? {
        val (minutes, cutOff) = when (fast) {
            is FastState.Eating -> fast.closesInMin to false
            is FastState.Open -> fast.closesInMin to true
            else -> return null
        }
        return NextAction.FastClosesSoon(minutes, cutOff).takeIf { minutes in 1..FAST_HEADS_UP_MIN }
    }

    /**
     * DR-B02: water pace — the goal spread evenly over the eating day ([dayStartMin]..[dayEndMin], the first
     * meal window's start to the last one's end). Behind = more than two cups under that line.
     */
    fun waterBehindPace(waterMl: Int, goalMl: Int, nowMin: Int, dayStartMin: Int, dayEndMin: Int): Boolean {
        if (goalMl <= 0 || dayEndMin <= dayStartMin) return false
        val share = ((nowMin - dayStartMin).toFloat() / (dayEndMin - dayStartMin)).coerceIn(0f, 1f)
        return goalMl * share - waterMl >= PACE_SLACK_ML
    }

    /** DR-28: the newest delivered, unexpired Claude message he hasn't read yet. */
    fun latestUnread(notes: List<NoteRef>, nowMillis: Long): NoteRef? = notes.filter {
        (it.state == MessageState.NEW || it.state == MessageState.NOTIFIED) &&
            it.deliverAt <= nowMillis &&
            (it.expiresAt == null || it.expiresAt > nowMillis)
    }.maxByOrNull { it.deliverAt }

    /**
     * 003 T319 (U-D-09): "Craving something?" on Today from 14:00 until the logical day ends (04:00) — when
     * snacking actually happens; mornings stay quiet.
     */
    fun cravingChip(minuteOfDay: Int): Boolean = minuteOfDay >= CRAVING_FROM || minuteOfDay < CRAVING_UNTIL

    /**
     * 006 T506 (FR-B13, A-11, R36): "usual now" chips under a meal — only the meal in state NOW, only today, never on
     * SNACK while the craving chip shows, never during a fast or after the cut-off, never in selection mode, never on a
     * Sick or Break day.
     */
    @Suppress("LongParameterList") // every condition A-11 names
    fun usualChips(
        slot: MealSlot,
        state: SlotState,
        dayOffset: Int,
        cravingChip: Boolean,
        fast: app.kalil.core.habits.FastState,
        selecting: Boolean,
        mode: app.kalil.core.layout.LifeMode,
    ): Boolean {
        val fasting = fast is app.kalil.core.habits.FastState.Fasting ||
            fast is app.kalil.core.habits.FastState.KitchenClosed
        val resting = mode == app.kalil.core.layout.LifeMode.SICK || mode == app.kalil.core.layout.LifeMode.BREAK
        val craving = slot == MealSlot.SNACK && cravingChip
        return state == SlotState.NOW && dayOffset == 0 && !craving && !fasting && !selecting && !resting
    }

    /** 0..1 fraction for bars; the exact number is always shown next to it. */
    fun fraction(value: Double, goal: Int): Float = if (goal <= 0) 0f else (value / goal).toFloat().coerceIn(0f, 1f)
}
