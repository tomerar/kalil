package app.kalil.day

import app.kalil.core.day.Consistency
import app.kalil.core.day.LoggedDay
import app.kalil.core.day.WeekBar
import app.kalil.core.day.WeekCount
import app.kalil.core.layout.LifeMode
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.core.logicalday.LogicalDay
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.lifemode.LifeModeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate
import javax.inject.Inject

/** Today's consistency chip (FR-E61; null = nothing to count yet) and the 8 weekly bars (FR-E62), oldest first. */
data class ConsistencyUi(val week: WeekCount? = null, val bars: List<WeekBar> = emptyList())

/**
 * 008 T552 (FR-E60…E62, D-73): logged days through the one rule (`LoggedDay`: a live entry eaten by now, a state or a
 * skip — water alone never), Sick/Break days left out, nothing before the first data day (the profile's creation or
 * the first logged day, G8-20). The same reading feeds the Today chip, its sheet and Progress › Insights.
 */
class ConsistencySource
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val lifeModes: LifeModeRepository,
    ) {
        /** Re-read when [days] (the logical day) rolls over and on every food, day-state, mode or profile change. */
        @OptIn(ExperimentalCoroutinesApi::class)
        fun observe(days: Flow<String>): Flow<ConsistencyUi> = days.distinctUntilChanged().flatMapLatest { day ->
            val today = LocalDate.parse(day)
            val since = today.minusWeeks(WEEKS.toLong()).toString()
            combine(
                db.foodEntryDao().observeEntryTimes(since),
                db.dayStatusDao().observeSince(since),
                lifeModes.observePeriods(),
                db.profileDao().observe(),
            ) { times, rows, periods, profile ->
                val now = clock.nowMillis()
                val byDay = times.groupBy({ it.logicalDay }, { it.loggedAt })
                val states = rows.associateBy { it.logicalDay }
                val logged = (byDay.keys + states.keys).filter {
                    LoggedDay.isLogged(byDay[it].orEmpty(), now, states[it]?.rowState())
                }.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
                val range = generateSequence(LocalDate.parse(since)) { it.plusDays(1) }.takeWhile { it <= today }
                val paused = range.filter { LifeModeRules.modeOn(it, periods) in PAUSED }.toSet()
                val created = profile?.let { LogicalDay.of(it.createdAt, clock.zone()) }
                val first = listOfNotNull(created, logged.minOrNull()).minOrNull()
                ConsistencyUi(
                    Consistency.week(logged, paused, today, first),
                    Consistency.bars(logged, paused, today, first, WEEKS),
                )
            }
        }.distinctUntilChanged()

        private companion object {
            const val WEEKS = 8
            val PAUSED = setOf(LifeMode.SICK, LifeMode.BREAK)
        }
    }
