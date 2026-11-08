package app.kalil.habits

import app.kalil.core.habits.InsightStats
import app.kalil.core.habits.Insights
import app.kalil.core.habits.OffScheduleEvent
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.FastStatus
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** What Progress › Eating patterns shows (T080, FR-032, US4 #6). */
data class PatternsUi(
    val insights: Insights?,
    /** Logged days in the last 30 (patterns appear from 7). */
    val daysWithData: Int,
    val fastsCompleted: Int,
    val fastsTotal: Int,
)

/** Builds the deterministic stats from the last 30 days of off-schedule entries, check-ins and fasts. */
@Singleton
class InsightsLoader
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
    ) {
        suspend fun load(): PatternsUi {
            val today = LocalDate.parse(clock.stamp().logicalDay)
            val from = today.minusDays(WINDOW_DAYS).toString()
            val entries = db.foodEntryDao().all().filter { it.deletedAt == null && it.logicalDay >= from }
            val reasons = db.checkInDao().all().filter { it.deletedAt == null }.associate { it.entryId to it.reason }
            val events = entries.filter { it.offSchedule }.map { e ->
                val day = LocalDate.parse(e.logicalDay)
                OffScheduleEvent(
                    dayIndex = day.toEpochDay().toInt(),
                    dayOfWeek = day.dayOfWeek,
                    minuteOfDay = LogicalDay.minuteOfDay(e.loggedAt, e.tzOffsetMin),
                    reason = reasons[e.id],
                )
            }
            val loggedDays = entries.map { it.logicalDay }.toSet().map { LocalDate.parse(it).dayOfWeek }
            val days = loggedDays.size
            val fromMillis = clock.nowMillis() - WINDOW_DAYS * DAY_MILLIS
            val fasts = db.fastLogDao().all().filter {
                it.deletedAt == null &&
                    it.status != FastStatus.ACTIVE &&
                    it.startAt >= fromMillis
            }
            return PatternsUi(
                insights = InsightStats.compute(events, loggedDays),
                daysWithData = days,
                fastsCompleted = fasts.count { it.status == FastStatus.COMPLETED },
                fastsTotal = fasts.size,
            )
        }

        private companion object {
            const val WINDOW_DAYS = 30L
            const val DAY_MILLIS = 24 * 60 * 60 * 1000L
        }
    }
