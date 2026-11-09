package app.kalil.coach

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kalil.core.coach.WeeklyStats
import app.kalil.core.coach.WeeklySummaryStats
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.logicalday.LogicalDay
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
 * Weekly summary (T090, US7 #1, #5, FR-063): Sunday 21:00 (or the first run after it) sums up the
 * week that just ended (Sun–Sat): the numbers (D-52: no in-app AI narrative; old rows keep theirs).
 * Saved in weekly_summary (backed up) and pushed to `summaries/weekly/` by the data-repo sync.
 */
@Singleton
class WeeklySummary
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val loader: CoachContextLoader,
        private val clock: DayClock,
    ) {
        private val lock = Mutex()

        /**
         * The newest new summary (to notify about), or null. Catches up to [CATCH_UP_WEEKS] missed weeks
         * (deferred work, phone off) and retries a missing narrative for a week (review M3).
         */
        suspend fun runIfDue(): WeeklySummaryEntity? = lock.withLock {
            val now = clock.stamp()
            val today = LocalDate.parse(now.logicalDay)
            val thisWeek = WorkoutStats.weekStart(today)
            val minute = LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin)
            // Minutes since the 04:00 day start: 00:30 on the logical Sunday is after its 21:00.
            val start = app.kalil.core.habits.FastingPlan.DEFAULT_DAY_START
            val beforeRun = Math.floorMod(minute - start, MINUTES_PER_DAY) < RUN_AT - start
            val lastDue = if (today == thisWeek && beforeRun) thisWeek.minusWeeks(2) else thisWeek.minusWeeks(1)
            val profile = db.profileDao().get() ?: return@withLock null
            val rows = db.weeklySummaryDao().all().filter { it.deletedAt == null }
            var newest: WeeklySummaryEntity? = null
            for (back in CATCH_UP_WEEKS - 1 downTo 0) {
                val week = lastDue.minusWeeks(back.toLong())
                val existing = rows.firstOrNull { it.weekStart == week.toString() }
                val days = if (existing ==
                    null
                ) {
                    (0 until DAYS).map { loader.day(week.plusDays(it.toLong()).toString()) }
                } else {
                    emptyList()
                }
                if (days.none { it.logged }) continue // already summed up, or nothing logged that week
                val stats = stats(week, days, profile.waterGoalMl, profile)
                val stamp = clock.stamp().epochMillis
                val row = WeeklySummaryEntity(
                    DayClock.newId(),
                    stamp,
                    stamp,
                    null,
                    week.toString(),
                    json.encodeToString(WeeklyStats.serializer(), stats),
                    null, // D-52: no in-app AI narrative — the numbers are the summary; Claude reviews in his app
                    stamp,
                )
                db.weeklySummaryDao().upsert(row)
                newest = row
            }
            newest
        }

        /**
         * SM-T-17: the summary saved but not announced yet (the run died between saving and posting) — the newest
         * live row without noticePostedAt, made in the last [NOTICE_WINDOW_MS] (older rows never notify late).
         */
        suspend fun unannounced(): WeeklySummaryEntity? {
            val now = clock.stamp().epochMillis
            return db.weeklySummaryDao().all()
                .filter { it.deletedAt == null && it.noticePostedAt == null && now - it.createdAt < NOTICE_WINDOW_MS }
                .maxByOrNull { it.weekStart }
        }

        /** Single-column write: the notice for [id] was posted. */
        suspend fun announced(id: String) = db.weeklySummaryDao().markNoticePosted(id, clock.stamp().epochMillis)

        /** The week's numbers for the 7 days from [week] (Sun–Sat here; Mon–Sun for the Weekly Story). */
        suspend fun stats(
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
                floorKcal = profile.calorieFloorKcal,
            )
        }

        companion object {
            /** Sunday 21:00 — before quiet hours, delivered with sound (US7 #1, A1). */
            const val RUN_AT = 21 * 60
            private const val DAYS = 7
            private const val CATCH_UP_WEEKS = 4
            private const val MINUTES_PER_DAY = 24 * 60
            private const val NOTICE_WINDOW_MS = 2 * 24 * 60 * 60_000L
            val json = Json { ignoreUnknownKeys = true }

            fun parse(row: WeeklySummaryEntity): WeeklyStats? =
                runCatching { json.decodeFromString(WeeklyStats.serializer(), row.statsJson) }.getOrNull()
        }
    }

/**
 * Checks hourly (21:00 due → delivered by 22:00, before default quiet hours); acts once per week
 * (a missed Sunday is caught up on the next run).
 */
@HiltWorker
class WeeklySummaryWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val summary: WeeklySummary,
        private val stories: WeeklyStories,
        private val reminders: app.kalil.notify.ReminderRepository,
        private val clock: DayClock,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            // 002 T234: the Weekly Story is ready from Monday 06:00 (same hourly worker, no extra wake-up).
            runCatching { stories.runIfDue() }
            summary.runIfDue()
            // SM-T-17: the notice follows the saved row (noticePostedAt), so a run that died after saving still
            // announces it — once.
            summary.unannounced()?.let {
                // Quiet hours: posted silently, never a sound at night (review M5).
                val minute = clock.stamp().let { s -> LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin) }
                WeeklySummaryNotice.post(applicationContext, it, silent = reminders.quietHours().contains(minute))
                summary.announced(it.id)
            }
            return Result.success()
        }

        companion object {
            private const val UNIQUE = "weekly-summary"
            private const val EVERY_HOURS = 1L

            fun schedule(context: Context) {
                val request = PeriodicWorkRequestBuilder<WeeklySummaryWorker>(EVERY_HOURS, TimeUnit.HOURS).build()
                WorkManager.getInstance(
                    context,
                ).enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, request) // UPDATE: 3 h → 1 h
            }
        }
    }
