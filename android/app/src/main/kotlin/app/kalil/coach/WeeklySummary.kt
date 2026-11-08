package app.kalil.coach

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.ChatTurn
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.coach.WeeklyStats
import app.kalil.core.coach.WeeklySummaryStats
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.Language
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.WeeklySummaryEntity
import app.kalil.data.repo.DayClock
import app.kalil.domain.ConfirmedWeights
import app.kalil.domain.CurrentTarget
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Weekly summary (T090, US7 #1, #5, FR-063): Sunday 20:00 (or the first run after it) sums up the
 * week that just ended (Sun–Sat). Numbers always; the AI narrative only when AI is available.
 * Saved in weekly_summary (backed up) and pushed to `summaries/weekly/` by the data-repo sync.
 */
@Singleton
class WeeklySummary
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val loader: CoachContextLoader,
        private val ai: AiProvider,
        private val limiter: AiRateLimiter,
        private val clock: DayClock,
    ) {
        private val lock = Mutex()

        /** The new summary, or null when not due / already written / nothing to sum up. */
        suspend fun runIfDue(): WeeklySummaryEntity? = lock.withLock {
            val now = clock.stamp()
            val today = LocalDate.parse(now.logicalDay)
            val thisWeek = WorkoutStats.weekStart(today)
            val minute = LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin)
            if (today == thisWeek && minute < RUN_AT) return@withLock null
            val week = thisWeek.minusWeeks(1)
            if (db.weeklySummaryDao().all().any {
                    it.deletedAt == null && it.weekStart == week.toString()
                }
            ) {
                return@withLock null
            }
            val profile = db.profileDao().get() ?: return@withLock null
            val days = (0 until DAYS).map { loader.day(week.plusDays(it.toLong()).toString()) }
            if (days.none { it.logged }) return@withLock null
            val stats = stats(week, days, profile.waterGoalMl, profile)
            val language = if (profile.language == Language.HE) "he" else "en"
            val narrative = narrative(language, WeeklySummaryStats.markdown(week.toString(), stats, null))
            val row = WeeklySummaryEntity(
                DayClock.newId(),
                now.epochMillis,
                now.epochMillis,
                null,
                week.toString(),
                json.encodeToString(WeeklyStats.serializer(), stats),
                narrative,
                now.epochMillis,
            )
            db.weeklySummaryDao().upsert(row)
            row
        }

        private suspend fun stats(
            week: LocalDate,
            days: List<app.kalil.core.coach.CoachDay>,
            waterGoal: Int,
            profile: app.kalil.data.entity.ProfileEntity,
        ): WeeklyStats {
            val end = week.plusDays(DAYS - 1L)
            val weights = db.weightEntryDao().all().filter { it.deletedAt == null }
            val trend = WeightTrend.compute(
                weights.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) },
                ConfirmedWeights.days(weights),
            )

            fun trendOn(d: LocalDate) = trend.lastOrNull { !it.day.isAfter(d) }?.trendKg
            val latest = weights.filter { it.logicalDay <= end.toString() }.maxByOrNull { it.logicalDay }?.kg
            val target = CurrentTarget.kcal(profile, latest, end.toString(), db.targetHistoryDao().all())
            val planned = WorkoutStats.plannedDays(
                db.workoutPlanDao().all().filter {
                    it.deletedAt == null
                }.map { it.daysMask },
            )
            val done = db.workoutLogDao().all().filter {
                it.deletedAt == null &&
                    LocalDate.parse(it.logicalDay) in week..end
            }
                .map { it.logicalDay }.toSet().size
            return WeeklySummaryStats.compute(
                days,
                waterGoalMl = waterGoal,
                targetKcal = target,
                workoutsDone = minOf(done, planned),
                workoutsPlanned = planned,
                trendStartKg = trendOn(week.minusDays(1)),
                trendEndKg = trendOn(end),
            )
        }

        /** Optional (US7 #5): any AI problem → no narrative, the numbers still ship. */
        private suspend fun narrative(language: String, numbers: String): String? {
            val now = clock.stamp()
            if (limiter.tryAcquire(now.epochMillis, now.logicalDay) !is AiRateLimiter.Decision.Allowed) return null
            return when (
                val r = ai.chat(WeeklySummaryStats.narrativePrompt(language), numbers, listOf(ChatTurn(true, ASK)))
            ) {
                is AiResult.Ok -> r.value.take(MAX_NARRATIVE)
                else -> null
            }
        }

        companion object {
            /** Sunday 20:00 (US7 #1). */
            const val RUN_AT = 20 * 60
            private const val DAYS = 7
            private const val MAX_NARRATIVE = 2000
            private const val ASK = "Write this week's review."
            val json = Json { ignoreUnknownKeys = true }

            fun parse(row: WeeklySummaryEntity): WeeklyStats? =
                runCatching { json.decodeFromString(WeeklyStats.serializer(), row.statsJson) }.getOrNull()
        }
    }

/** Checks a few times a day; acts once per week (a missed Sunday is caught up on the next run). */
@HiltWorker
class WeeklySummaryWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val summary: WeeklySummary,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            summary.runIfDue()?.let { WeeklySummaryNotice.post(applicationContext, it) }
            return Result.success()
        }

        companion object {
            private const val UNIQUE = "weekly-summary"
            private const val EVERY_HOURS = 3L

            fun schedule(context: Context) {
                val request = PeriodicWorkRequestBuilder<WeeklySummaryWorker>(EVERY_HOURS, TimeUnit.HOURS).build()
                WorkManager.getInstance(
                    context,
                ).enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }
    }
