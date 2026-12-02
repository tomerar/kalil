package app.kalil.day

import app.kalil.core.day.Lapse
import app.kalil.core.day.LapseDay
import app.kalil.core.day.LapseLine
import app.kalil.core.day.LoggedDay
import app.kalil.core.layout.LifeMode
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.core.today.NextAction
import app.kalil.core.today.TodayRules
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.lifemode.LifeModeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt

/** Today's morning (FR-E50, FR-E70): the yesterday card and the one kind line; both null after 12:00. */
data class Morning(val card: NextAction.Yesterday? = null, val lapse: Lapse? = null)

/**
 * 008 T551: what Today's morning says about yesterday — the yesterday card (`TodayRules.yesterdayCard`) and the lapse
 * line (`LapseLine`), read through the one "logged day" rule (FR-E60) and the device-only „לא עכשיו“ marks.
 */
class MorningSource
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val food: FoodRepository,
        private val closeDay: CloseDaySource,
        private val lifeModes: LifeModeRepository,
        private val local: DeviceLocalStore,
    ) {
        /** Re-read as [now] (day, minute) enters or leaves the morning, on food / day / mode changes and marks. */
        @OptIn(ExperimentalCoroutinesApi::class)
        fun observe(now: Flow<Pair<String, Int>>): Flow<Morning> = combine(
            now.map { (day, minute) -> day to if (minute in MORNING_FROM until MORNING_UNTIL) MORNING_FROM else 0 }
                .distinctUntilChanged(),
            db.invalidationTracker.createFlow("food_entry", "day_status", "life_mode", "meal_window", "profile"),
            local.changes,
        ) { at, _, _ -> at }.mapLatest { (day, minute) -> runCatching { read(day, minute) }.getOrDefault(Morning()) }

        suspend fun read(today: String, nowMin: Int): Morning {
            if (nowMin !in MORNING_FROM until MORNING_UNTIL) return Morning()
            val date = LocalDate.parse(today)
            val days = (0L..LOOKBACK).map { date.minusDays(it).toString() }
            val logged = loggedDays(days)
            // U1: nothing logged before today (a fresh install) → no card, no line. R9: a lapse longer than the
            // look-back is not a fresh install — any earlier entry counts.
            if (days.drop(1).none { it in logged } && !db.foodEntryDao().anyLiveBefore(days.last())) return Morning()
            val marks = local.morningMarks()
            val data = closeDay.read(date.minusDays(1).toString())
            val card = TodayRules.yesterdayCard(data.reading, nowMin, marks.cardHidden == today)
            if (marks.lapseHidden == today) return Morning(card)
            val lastCalm = marks.lastCalm?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val lapse = LapseLine.of(
                lapseDay(date, data, logged),
                missedDays(date, logged),
                today in logged,
                lastCalm,
                date,
            )
            if (lapse == Lapse.CALM && marks.lastCalm != today) local.calmShown(today)
            return Morning(card, lapse)
        }

        /** „לא עכשיו“: the card (and its line) or the one-line card, for [day] only. */
        suspend fun hide(day: String, card: Boolean) = local.hideMorning(day, card)

        private suspend fun lapseDay(today: LocalDate, data: CloseDayData, logged: Set<String>): LapseDay {
            val y = today.minusDays(1)
            val entries = food.observeDay(y.toString()).first().filter { it.counts }
            return LapseDay(
                logged = y.toString() in logged,
                kcal = entries.sumOf { it.kcal }.roundToInt(),
                targetKcal = closeDay.target(y.toString()),
                state = data.reading.state,
                pendingPhotos = data.reading.pendingPhotos.size,
                mode = LifeModeRules.modeOn(y, lifeModes.periods()),
            )
        }

        /** Unlogged days in a row ending yesterday; a Sick/Break day is skipped over, a logged day ends the run. */
        private suspend fun missedDays(today: LocalDate, logged: Set<String>): Int {
            val periods = lifeModes.periods()
            return generateSequence(today.minusDays(1)) { it.minusDays(1) }
                .take(LOOKBACK.toInt())
                .takeWhile { it.toString() !in logged }
                .count { LifeModeRules.modeOn(it, periods) !in PAUSED }
        }

        /** FR-E60 through `LoggedDay`: a live entry eaten by now, a state, or a skip; water alone never. */
        private suspend fun loggedDays(days: List<String>): Set<String> {
            val now = clock.nowMillis()
            val times = db.foodEntryDao().liveOnDays(days).groupBy({ it.logicalDay }, { it.loggedAt })
            val rows = db.dayStatusDao().liveOnDays(days).associateBy { it.logicalDay }
            return days.filter { LoggedDay.isLogged(times[it].orEmpty(), now, rows[it]?.rowState()) }.toSet()
        }

        private companion object {
            const val LOOKBACK = 30L
            const val MORNING_FROM = app.kalil.core.day.DayState.DAY_START_MIN // R10: the one day-start constant
            const val MORNING_UNTIL = 12 * 60
            val PAUSED = setOf(LifeMode.SICK, LifeMode.BREAK)
        }
    }
