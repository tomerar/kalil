package app.kalil.core.reminders

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.notify.NotificationIntensityRules
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What the water planner knows (T418, G14): today's goal and drinks, the quiet hours (wake/sleep, Day setup), his
 * usual cup, the nudges already posted (epoch millis), the logical day he muted water on, the intensity (DR-02) and
 * when he last logged a drink ([lastDrinkAt]: no nudge right after he drank, even while still behind).
 */
data class WaterPaceState(
    val goalMl: Int,
    val drankMl: Int,
    val quiet: QuietHours,
    val cupMl: Int = FluidPace.DEFAULT_CUP_ML,
    val nudges: List<Long> = emptyList(),
    val mutedDay: LocalDate? = null,
    val intensity: NotificationIntensity = NotificationIntensity.INTENSE,
    val lastDrinkAt: Long? = null,
)

/**
 * T418 smart reminders (US-L9, G14, FR-L12, DR-B10, G25): the pure rules the app's planners follow. Water follows
 * [FluidPace] — a nudge only when behind, re-checked when the alarm fires; a day that is done (goal met, muted, past
 * the last hour before sleep) arms tomorrow's first nudge, so nothing polls. Meal reminders offer at most three
 * actions (Android shows three), Later always among them.
 */
object SmartReminders {
    /** Android shows at most three notification actions. */
    const val MAX_ACTIONS = 3
    private const val WIND_DOWN_MIN = 30
    private const val DAY_MIN = 24 * 60
    private const val MINUTE_MS = 60_000L

    /** No water nudge within this long after he logged a drink — he is drinking (a nudge then reads as a nag). */
    const val AFTER_DRINK_MIN = 30L

    enum class MealAction { SAME_AS_YESTERDAY, LOG_FAVORITE, SNAP_IN_CLAUDE, LATER, MUTE_TODAY }

    /** Wake and sleep (minutes of day) from the quiet hours Day setup writes (sleep − 30 min → wake). */
    fun awake(quiet: QuietHours): Pair<Int, Int> =
        quiet.endMin to Math.floorMod(quiet.startMin + WIND_DOWN_MIN, DAY_MIN)

    /** "Mute today" lasts until the logical day ends (the day start, not midnight; 23/25 h on DST days). */
    fun muteEnd(now: Long, zone: ZoneId, dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR): Long =
        LogicalDay.bounds(LogicalDay.of(now, zone, dayStartHour), zone, dayStartHour).second

    fun isMuted(
        mutedDay: LocalDate?,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): Boolean = mutedDay != null && mutedDay == LogicalDay.of(now, zone, dayStartHour)

    /** Re-check when the water alarm fires: nudge now? Never while muted, only when behind pace (G14). */
    fun waterNudgeNow(
        s: WaterPaceState,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): Boolean = !isMuted(s.mutedDay, now, zone, dayStartHour) &&
        FluidPace.shouldNudgeNow(today(s, now, zone, dayStartHour))

    /** A "Later" he asked for: still a cup behind (and not muted) — the spacing and daily cap don't apply. */
    fun behindNow(
        s: WaterPaceState,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): Boolean {
        if (isMuted(s.mutedDay, now, zone, dayStartHour)) return false
        val i = today(s, now, zone, dayStartHour)
        return FluidPace.isBehind(i.goalMl, i.drankMl, i.window, i.now, i.cupMl)
    }

    /**
     * The water alarm's time: today's next nudge ([FluidPace.nextNudge], spaced by intensity, never while muted), else
     * tomorrow's first (nothing drunk yet, no nudges yet) — always one alarm while the reminder is on.
     */
    fun nextWaterNudge(
        s: WaterPaceState,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): Long? {
        FluidPace.nextNudge(today(s, now, zone, dayStartHour))?.let { return it.toEpochMilli() }
        if (s.goalMl <= 0) return null
        val tomorrow = LogicalDay.of(now, zone, dayStartHour).plusDays(1)
        val (wake, sleep) = awake(s.quiet)
        val input = PaceInput(
            goalMl = s.goalMl,
            drankMl = 0,
            window = FluidPace.window(tomorrow, wake, sleep, zone),
            now = Instant.ofEpochMilli(maxOf(now, muteEnd(now, zone, dayStartHour))),
            quiet = s.quiet,
            zone = zone,
            cupMl = s.cupMl,
        )
        return FluidPace.nextNudge(input)?.toEpochMilli()
    }

    private fun today(s: WaterPaceState, now: Long, zone: ZoneId, dayStartHour: Int): PaceInput {
        val day = LogicalDay.of(now, zone, dayStartHour)
        val (wake, sleep) = awake(s.quiet)
        val todays = s.nudges.filter { LogicalDay.of(it, zone, dayStartHour) == day }.sorted()
        val gap = NotificationIntensityRules.waterIntervalMin(FluidPace.MIN_GAP_MIN.toInt(), s.intensity)
        val spaced = todays.lastOrNull()?.let { it + gap * MINUTE_MS }
        val muted = muteEnd(now, zone, dayStartHour).takeIf { isMuted(s.mutedDay, now, zone, dayStartHour) }
        val drank = s.lastDrinkAt?.let { it + AFTER_DRINK_MIN * MINUTE_MS }
        return PaceInput(
            goalMl = s.goalMl,
            drankMl = s.drankMl,
            window = FluidPace.window(day, wake, sleep, zone),
            now = Instant.ofEpochMilli(now),
            quiet = s.quiet,
            zone = zone,
            cupMl = s.cupMl,
            lastReminderAt = todays.lastOrNull()?.let(Instant::ofEpochMilli),
            remindersToday = todays.size,
            notBefore = listOfNotNull(spaced, muted, drank).maxOrNull()?.let(Instant::ofEpochMilli),
        )
    }

    /**
     * The meal reminder's actions (DR-B10, G25), at most [MAX_ACTIONS]: one way to log it in a tap ("כמו אתמול",
     * else his favorite), "צלם ב-Claude" when Claude is installed, Later always; a free place goes to the favorite,
     * then to "mute today".
     */
    fun mealActions(yesterday: Boolean, favorite: Boolean, claude: Boolean): List<MealAction> {
        val log = when {
            yesterday -> MealAction.SAME_AS_YESTERDAY
            favorite -> MealAction.LOG_FAVORITE
            else -> null
        }
        val actions = listOfNotNull(log, MealAction.SNAP_IN_CLAUDE.takeIf { claude }).toMutableList()
        if (favorite && log != MealAction.LOG_FAVORITE && actions.size < MAX_ACTIONS - 1) {
            actions += MealAction.LOG_FAVORITE
        }
        actions += MealAction.LATER
        if (actions.size < MAX_ACTIONS) actions += MealAction.MUTE_TODAY
        return actions
    }

    /**
     * DR-B10 "Log favorite": among his favorites ([favorites], in his order) the one he logged most in [slot]
     * ([used] = slot → library food id of recent items), else his first favorite; null = no favorites.
     */
    fun favoriteFor(slot: MealSlot, favorites: List<String>, used: List<Pair<MealSlot, String>>): String? {
        val counts = used.filter { it.first == slot && it.second in favorites }.groupingBy { it.second }.eachCount()
        return counts.maxByOrNull { (id, n) -> n * favorites.size - favorites.indexOf(id) }?.key
            ?: favorites.firstOrNull()
    }

    /** The "להזיז?" card asks about one meal at a time: the earliest window first. */
    fun firstSuggestion(
        suggestions: List<MoveSuggestion>,
    ): MoveSuggestion? = suggestions.minByOrNull { it.current.startMin }
}
