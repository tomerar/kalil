package app.kalil.coach

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.FastStatus
import app.kalil.core.story.StoryInput
import app.kalil.core.story.WeeklyStory
import app.kalil.core.story.WeeklyStoryBuilder
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.WeeklyStoryEntity
import app.kalil.data.repo.DayClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** A stored story with its parsed cards and Claude's optional narrative. */
data class StoryUi(val row: WeeklyStoryEntity, val story: WeeklyStory)

/**
 * Weekly Story (002 FR-D10, T234): from Monday 06:00 the week Mon–Sun just ended becomes 5 deterministic
 * cards, stored in weekly_story (backed up). Claude may add a narrative: its SUMMARY message with dedupeKey
 * `weekly-story-<Monday>` (ops/claude-review-prompt.md); without it the cards are complete (F18 M1).
 */
@Singleton
class WeeklyStories
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val loader: CoachContextLoader,
        private val summary: WeeklySummary,
        private val clock: DayClock,
        /** B1 (BUG-023): stamped by the one WriteClock. */
        private val stamps: app.kalil.data.repo.WriteClock = app.kalil.data.repo.WriteClock.forDatabase(clock, db),
    ) {
        private val lock = Mutex()

        /** Builds the latest week's story if it isn't stored yet; fills Claude's narrative when it arrives. */
        suspend fun runIfDue(): WeeklyStoryEntity? = lock.withLock {
            val now = clock.stamp()
            val today = LocalDate.parse(now.logicalDay)
            val week = WeeklyStoryBuilder.weekToShow(today, LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin))
                ?: return@withLock null
            val profile = db.profileDao().get() ?: return@withLock null
            // No story for a week before Kalil was set up (nothing to tell, and "rough" would be unkind).
            val setUp = dayOf(profile.createdAt)
            if (setUp > week) return@withLock null
            val existing = db.weeklyStoryDao().all().firstOrNull { it.deletedAt == null && it.weekStart == "$week" }
            if (existing != null) return@withLock fillNarrative(existing)
            val end = week.plusDays(DAYS - 1L)
            val days = (0 until DAYS).map { loader.day(week.plusDays(it.toLong()).toString()) }
            val stats = summary.stats(week, days, profile.waterGoalMl, profile)
            // Life modes (FR-D09): paused days neither count as planned workouts nor shape the story.
            val periods = app.kalil.lifemode.LifeModeRepository(db, clock).periods()
            val weekDays = (0L until DAYS).map { week.plusDays(it) }
            val paused = weekDays.filter {
                app.kalil.core.lifemode.LifeModeRules.effects(
                    app.kalil.core.lifemode.LifeModeRules.modeOn(it, periods),
                ).streaksPaused
            }.toSet()
            val masks = db.workoutPlanDao().all().filter { it.deletedAt == null }.map { it.daysMask }
            val planned = weekDays.count { d ->
                d !in paused && masks.any { it and app.kalil.movement.MovementRepository.maskOf(d.dayOfWeek) != 0 }
            }
            val done = minOf(stats.workouts.substringBefore("/").toIntOrNull() ?: 0, planned)
            val fasts = db.fastLogDao().all().count {
                it.deletedAt == null &&
                    it.status == FastStatus.COMPLETED &&
                    it.actualEndAt != null &&
                    dayOf(it.actualEndAt!!) in week..end
            }
            val story = WeeklyStoryBuilder.build(StoryInput(end, stats, done, planned, fasts, paused.size))
            val stamp = clock.nowMillis()
            val row = WeeklyStoryEntity(
                DayClock.newId(),
                stamp,
                stamp,
                weekStart = "$week",
                cardsJson = json.encodeToString(WeeklyStory.serializer(), story),
                narrative = narrativeFor(week),
            )
            db.weeklyStoryDao().upsert(row)
            row
        }

        /** Stories newest first (Today offers the newest unseen one; Progress lists them all). */
        fun observe(): Flow<List<StoryUi>> = db.weeklyStoryDao().observeLive().map { rows ->
            rows.mapNotNull { r -> parse(r)?.let { StoryUi(r, it) } }
        }

        suspend fun markViewed(id: String) {
            val row = db.weeklyStoryDao().all().firstOrNull { it.id == id && it.viewedAt == null } ?: return
            db.weeklyStoryDao().upsert(row.copy(viewedAt = clock.nowMillis(), updatedAt = stamps.stamp(row.updatedAt)))
        }

        private suspend fun fillNarrative(row: WeeklyStoryEntity): WeeklyStoryEntity? {
            if (row.narrative != null) return null
            val text = narrativeFor(LocalDate.parse(row.weekStart)) ?: return null
            db.weeklyStoryDao().upsert(row.copy(narrative = text, updatedAt = stamps.stamp(row.updatedAt)))
            return null
        }

        private suspend fun narrativeFor(week: LocalDate): String? = db.claudeMessageDao().all().firstOrNull {
            it.deletedAt == null && it.dedupeKey == narrativeKey(week)
        }?.bodyMd

        private suspend fun dayOf(millis: Long): LocalDate = LocalDate.parse(clock.stamp(millis).logicalDay)

        companion object {
            private const val DAYS = 7
            val json = Json { ignoreUnknownKeys = true }

            fun narrativeKey(week: LocalDate) = "weekly-story-$week"

            fun parse(row: WeeklyStoryEntity): WeeklyStory? =
                runCatching { json.decodeFromString(WeeklyStory.serializer(), row.cardsJson) }.getOrNull()
        }
    }
