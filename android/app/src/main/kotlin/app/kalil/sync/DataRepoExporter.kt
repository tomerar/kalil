package app.kalil.sync

import app.kalil.backup.BackupService
import app.kalil.core.fasting.FastingDay
import app.kalil.core.habits.FastingPlan
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FastStatus
import app.kalil.core.model.Language
import app.kalil.core.target.DayTarget
import app.kalil.core.trend.TrendPoint
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.CheckInEntity
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.Stamp
import app.kalil.data.settings.SettingsStore
import app.kalil.day.dayEntry
import app.kalil.day.rowState
import app.kalil.domain.ConfirmedWeights
import app.kalil.domain.CurrentTarget
import app.kalil.food.PhotoStore
import app.kalil.habits.CravingTimer
import app.kalil.habits.HabitsRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** `id` lets Claude target one item with an UPDATE_ITEM proposal. */
@Serializable
data class DayItem(
    val id: String,
    val name: String,
    /** The amount as logged (1.4): [qty] [unit], e.g. 4 piece; null when unknown. */
    val qty: Double? = null,
    val unit: String? = null,
    val grams: Double? = null,
    /** A drink item's volume (1.4). */
    val ml: Double? = null,
    val kcal: Int,
    /** D4-08 (data-repo-layout): a drink item's code from claude-meal-share.md (its drinks-diary row's). */
    val drink: String? = null,
)

/** One row of the day's drinks diary (1.4): `drink` code from claude-meal-share.md. */
@Serializable data class DrinkDto(val time: String, val drink: String, val ml: Int)

@Serializable
data class DayMeal(
    val entryId: String,
    /** The entry's updatedAt — Claude echoes it as `basedOn.entryUpdatedAt` (A3). */
    val updatedAt: Long,
    val time: String,
    val slot: String,
    val kcal: Int,
    val source: String,
    val photo: String? = null,
    val items: List<DayItem>,
    val offSchedule: Boolean,
    /** The check-in reason of an off-schedule meal (HUNGRY, BORED, …), or null when none was given. */
    val checkIn: String? = null,
    val claudeReviewed: Boolean,
    /** NONE/PENDING/PROPOSED/CONFIRMED/FAILED — only NONE/CONFIRMED count in eatenKcal. */
    val aiStatus: String,
)

/** contracts/data-repo-layout.md › Day file. */
@Serializable
data class DayFile(
    val day: String,
    val targetKcal: Int,
    val eatenKcal: Int,
    val proteinG: Int,
    val meals: List<DayMeal>,
    /** Every drink of the day (each counts 100 % toward [waterGoalMl]). */
    val fluidsMl: Int,
    /** Plain water only (`drink` = water). */
    val waterMl: Int,
    val waterGoalMl: Int,
    val drinks: List<DrinkDto> = emptyList(),
    /** `{mode, window, status}` (see FastingDay); null when no fasting plan is set. */
    val fasting: FastingDto? = null,
    val weightKg: Double? = null,
    /** The smoothed weight trend on that day (carried forward after the last weigh-in). */
    val trendKg: Double? = null,
    val steps: Int? = null,
    val workout: WorkoutDto? = null,
    val microWorkouts: MicroDto? = null,
    /** The adaptive target's completeness rule (DayTarget.isComplete): marked complete, or enough logged. */
    val complete: Boolean,
    /** 008 FR-E45: how he closed the day — `complete` · `partial` · `fasted`, or null (not closed). */
    val state: String? = null,
    /** 008 FR-E45: the meals he marked „לא אכלתי“ (slot names) — don't ask about them. */
    val skippedMeals: List<String> = emptyList(),
    /** 008 FR-E45: snapped photos still waiting for details (0 kcal until finished). */
    val photosAwaitingDetails: Int = 0,
)

/** Day file `fasting` — see FastingDay for the window and status vocabulary. */
@Serializable data class FastingDto(val mode: String, val window: String, val status: String)

/** profile.json `fasting`: the plan; [window] is null when mode is OFF; [preset] e.g. "16:8". */
@Serializable data class FastingConfigDto(val mode: String, val window: String? = null, val preset: String? = null)

/** The day's workout (first one logged, or the plan when none yet) — data-repo-layout.md › Day file. */
@Serializable
data class WorkoutDto(
    val planned: Boolean,
    val done: Boolean,
    val type: String? = null,
    val minutes: Int? = null,
    val km: Double? = null,
)

@Serializable data class MicroDto(val done: Int, val prompted: Int)

@Serializable data class WindowDto(val slot: String, val start: String, val end: String)

@Serializable
data class QuietDto(val start: String, val end: String)

@Serializable
data class ProfileFile(
    val language: String,
    val sex: String,
    val birthYear: Int,
    val heightCm: Double,
    val activityLevel: String,
    val goalWeightKg: Double,
    val paceKgPerWeek: Double,
    val mode: String,
    val calorieFloorKcal: Int,
    val manualTargetKcal: Int? = null,
    val targetKcal: Int,
    val proteinTargetG: Int,
    val waterGoalMl: Int,
    val stepGoal: Int,
    val notificationIntensity: String,
    val dayStartHour: Int,
    val timezone: String,
    val mealWindows: List<WindowDto>,
    /** Quiet hours "HH:mm" (no Claude notification then) and when the daily SUMMARY is due (A2). */
    val quietHours: QuietDto? = null,
    val dailySummaryAt: String? = null,
    /** 008 FR-E45 (T555 D8-04): when the close-day check really rings "HH:mm" (after quiet hours); absent = off. */
    val closeDayAt: String? = null,
    /** 002 FR-D09: the life mode now (Claude adapts its tone); absent = Normal. */
    val lifeMode: LifeModeDto? = null,
    /** DR-01: the fasting / cut-off plan. */
    val fasting: FastingConfigDto? = null,
)

@Serializable
data class LifeModeDto(val mode: String, val start: String, val plannedEnd: String? = null, val note: String? = null)

@Serializable
data class NowFile(
    val generatedAt: String,
    val day: String,
    val time: String,
    val targetKcal: Int,
    val eatenKcal: Int,
    val remainingKcal: Int,
    val proteinG: Int,
    val proteinTargetG: Int,
    /** Every drink so far today; [waterMl] is plain water only (as in the day file). */
    val fluidsMl: Int,
    val waterMl: Int,
    val waterGoalMl: Int,
    val mealsLogged: Int,
    /** DR-B04: today's legacy photo entries (PENDING/FAILED) that still need their food typed in. */
    val photosAwaitingManualEntry: Int,
    val lastMealAt: String? = null,
    /** DR-01: timers running right now. */
    val timers: TimersDto = TimersDto(),
)

/** state/now.json `timers`: the active fast and the craving "wait 10 minutes" end (ISO-8601 with offset). */
@Serializable
data class TimersDto(val fast: FastTimerDto? = null, val cravingWaitEndsAt: String? = null)

@Serializable data class FastTimerDto(val start: String, val plannedEnd: String)

/** replies/<messageId>.json — the owner's reaction to a Claude message (FR-086 outcomes). */
@Serializable
data class ReplyFile(
    val id: String,
    val state: String,
    val feedback: String? = null,
    val replyText: String? = null,
    val outcome: String? = null,
    val notifiedAt: String? = null,
    val actedAt: String? = null,
    val updatedAt: String,
)

/**
 * Builds the app-owned files of kalil-data (T049): exactly what ops/claude-review-prompt.md reads.
 * Only paths the app owns are ever written (ownership rules in the contract).
 */
@Singleton
class DataRepoExporter
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val backup: BackupService,
        private val photos: PhotoStore,
        private val settings: SettingsStore,
        private val clock: DayClock,
        private val craving: CravingTimer,
    ) {
        /** Reads the movement settings (stored in the reminder rows); no state of its own. */
        private val movement = app.kalil.movement.MovementRepository(db, clock)

        /** B1/G8: the newest write stamp in the DB (updatedAt or deletedAt) — the push cursor moves to it. */
        suspend fun writeStamp(): Long = backup.serializer().snapshot().maxStamp()

        /**
         * Files changed since [sinceMillis] (null = everything), plus profile/state/summary always. SyncService calls
         * it under DataMutex (G7, SM-D-09), so a restore never lands in the middle; the snapshot inside it is one
         * read transaction. (The day files read Room flows, which can't run inside a Room transaction.) 012 A-2 (d):
         * nothing is exported while the database is marked damaged.
         */
        suspend fun export(sinceMillis: Long?): List<RepoFile> =
            if (app.kalil.data.corrupt.CorruptionState.blocked()) emptyList() else exportLive(sinceMillis)

        private suspend fun exportLive(sinceMillis: Long?): List<RepoFile> {
            val profile = db.profileDao().get() ?: return emptyList()
            val s = settings.current()
            val now = clock.stamp()
            val weights = db.weightEntryDao().all().filter { it.deletedAt == null }
            val history = db.targetHistoryDao().all()
            val target = CurrentTarget.kcal(profile, weights.maxByOrNull { it.logicalDay }?.kg, now.logicalDay, history)
            val ctx = context(profile, now, weights, history)
            val profileFile = profileFile(profile, target, ctx.plan)
            val files = mutableListOf(file("profile.json", profileFile, ProfileFile.serializer()))
            val days =
                changedDays(sinceMillis) + now.logicalDay + LocalDate.parse(now.logicalDay).minusDays(1).toString()
            // F1-01: a malformed restored day never breaks the whole export.
            for (day in days.filter(DAY::matches).toSortedSet()) {
                val entries = food.observeDay(day).first()
                files += file("days/${monthDir(day)}/$day.json", dayFile(day, entries, ctx), DayFile.serializer())
                if (s.sharePhotosWithClaude) files += photoFiles(entries, sinceMillis)
            }
            files += file("state/now.json", nowFile(now, profile, target), NowFile.serializer())
            files +=
                RepoFile("summaries/latest.md", summary(profile.waterGoalMl, now.logicalDay, weights).toByteArray())
            // T090 (US7 #3): the weekly summary, right after it's written. SyncService pushes it only while
            // the file doesn't exist yet; after that Claude may edit it ("## Narrative") — never overwritten.
            db.weeklySummaryDao().all().filter {
                it.deletedAt == null &&
                    (sinceMillis == null || it.updatedAt > sinceMillis)
            }
                .forEach { w ->
                    val stats = app.kalil.coach.WeeklySummary.parse(w) ?: return@forEach
                    val name = app.kalil.core.coach.WeeklySummaryStats.isoWeekName(LocalDate.parse(w.weekStart))
                    val md = app.kalil.core.coach.WeeklySummaryStats.markdown(w.weekStart, stats, w.narrative)
                    files += RepoFile("$WEEKLY_PREFIX$name.md", md.toByteArray())
                }
            ctx.messages.filter { it.state.name != "NEW" && (sinceMillis == null || it.updatedAt > sinceMillis) }
                .forEach { files += file("replies/${it.remoteId}.json", reply(it), ReplyFile.serializer()) }
            // SM-D-04: the snapshot goes with every push that has changes (a GitHub restore never loses a day).
            // 009 A-6 (FR-RX52, D-79): built from REPO data only — the medication module never reaches the repo, and a
            // module-only write (a dose) never makes a new snapshot due.
            val data = backup.serializer().snapshot().forScope(app.kalil.backup.BackupScope.REPO)
            val snapshotDue =
                sinceMillis == null || backup.local.snapshotCursor() == null || data.maxStamp() > sinceMillis
            if (snapshotDue) {
                files += RepoFile(
                    SNAPSHOT,
                    backup.serializer().export(data, app.kalil.backup.BackupScope.REPO).toByteArray(),
                )
            }
            return files.distinctBy { it.path } // one file per path per commit (review M2)
        }

        /** Rows every day file of one export needs, read once. */
        private class ExportContext(
            val profile: ProfileEntity,
            val now: Stamp,
            val weights: List<WeightEntryEntity>,
            val history: List<TargetHistoryEntity>,
            val trend: List<TrendPoint>,
            val messages: List<ClaudeMessageEntity>,
            val plan: FastingPlan,
            val fasts: List<FastLogEntity>,
            val checkIns: List<CheckInEntity>,
        )

        private suspend fun context(
            profile: ProfileEntity,
            now: Stamp,
            weights: List<WeightEntryEntity>,
            history: List<TargetHistoryEntity>,
        ) = ExportContext(
            profile = profile,
            now = now,
            weights = weights,
            history = history,
            trend = WeightTrend.compute(
                weights.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) },
                ConfirmedWeights.days(weights),
            ),
            messages = db.claudeMessageDao().all(),
            plan = HabitsRepository(db, clock).plan().copy(dayStartMin = profile.dayStartHour * MINUTES_PER_HOUR),
            fasts = db.fastLogDao().all().filter { it.deletedAt == null },
            checkIns = db.checkInDao().all().filter { it.deletedAt == null && it.entryId != null },
        )

        private suspend fun profileFile(profile: ProfileEntity, target: Int, plan: FastingPlan): ProfileFile {
            val windows = db.mealWindowDao().all().filter { it.deletedAt == null }.sortedBy { it.startMin }
            val reminders = app.kalil.notify.ReminderRepository(db, clock)
            val quiet = reminders.quietHours()
            return ProfileFile(
                language = if (profile.language == Language.HE) "he" else "en",
                sex = profile.sex.name,
                birthYear = profile.birthYear,
                heightCm = profile.heightCm,
                activityLevel = profile.activityLevel.name,
                goalWeightKg = profile.goalWeightKg,
                paceKgPerWeek = profile.paceKgPerWeek,
                mode = profile.mode.name,
                calorieFloorKcal = profile.calorieFloorKcal,
                manualTargetKcal = profile.manualTargetKcal,
                targetKcal = target,
                proteinTargetG = profile.proteinTargetG,
                waterGoalMl = profile.waterGoalMl,
                stepGoal = profile.stepGoal,
                notificationIntensity = settings.intensity().name, // DR-02: the Settings › Reminders choice
                dayStartHour = profile.dayStartHour,
                timezone = clock.zone().id,
                mealWindows = windows.map { WindowDto(it.mealSlot.name, hhmm(it.startMin), hhmm(it.endMin)) },
                quietHours = QuietDto(hhmm(quiet.startMin), hhmm(quiet.endMin)),
                dailySummaryAt = hhmm(app.kalil.core.messages.DailySummaryTime.minuteOfDay(quiet)),
                closeDayAt = reminders.closeDayMinute()?.let(::hhmm),
                lifeMode = app.kalil.lifemode.LifeModeRepository(db, clock).open()?.let {
                    LifeModeDto(it.mode.name, it.startDay, it.plannedEndDay, it.note)
                },
                fasting = FastingConfigDto(
                    plan.mode.name,
                    FastingDay.window(plan),
                    db.fastingConfigDao().all().firstOrNull { it.deletedAt == null }?.preset,
                ),
            )
        }

        private fun photoFiles(entries: List<EntryWithItems>, since: Long?): List<RepoFile> = entries
            .filter { it.entry.photoPath != null && (since == null || it.entry.updatedAt > since) }
            .mapNotNull { e ->
                photos.file(e.entry.photoPath!!)?.takeIf { it.isFile }?.let { RepoFile(photoPath(e), it.readBytes()) }
            }

        private suspend fun nowFile(now: Stamp, profile: ProfileEntity, target: Int): NowFile {
            val today = food.observeDay(now.logicalDay).first()
            val counted = today.filter { it.counts }
            val eaten = counted.sumOf { it.kcal }.roundToInt()
            return NowFile(
                generatedAt = iso(now.epochMillis, now.tzOffsetMin),
                day = now.logicalDay,
                time = hhmm(LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin)),
                targetKcal = target,
                eatenKcal = eaten,
                remainingKcal = (target - eaten).coerceAtLeast(0),
                proteinG = counted.sumOf { it.proteinG }.roundToInt(),
                proteinTargetG = profile.proteinTargetG,
                fluidsMl = waterOn(now.logicalDay),
                waterMl = drinksOn(now.logicalDay).filter { it.drink == PLAIN_WATER }.sumOf { it.ml },
                waterGoalMl = profile.waterGoalMl,
                mealsLogged = counted.size,
                photosAwaitingManualEntry = today.count {
                    it.entry.aiStatus == AiStatus.PENDING ||
                        it.entry.aiStatus == AiStatus.FAILED
                },
                lastMealAt = counted.maxByOrNull {
                    it.entry.loggedAt
                }?.let { iso(it.entry.loggedAt, it.entry.tzOffsetMin) },
                timers = timers(now.epochMillis),
            )
        }

        private suspend fun timers(nowMillis: Long): TimersDto {
            val fast = db.fastLogDao().all().firstOrNull { it.deletedAt == null && it.status == FastStatus.ACTIVE }
            return TimersDto(
                fast = fast?.let { FastTimerDto(zoned(it.startAt), zoned(it.plannedEndAt)) },
                cravingWaitEndsAt = craving.endsAt()?.takeIf { it > nowMillis }?.let { zoned(it) },
            )
        }

        private fun zoned(millis: Long) = iso(millis, LogicalDay.offsetMinutes(millis, clock.zone()))

        /** How the fast that started on [day] went (its logical day in the current zone), the latest one. */
        private fun fastOn(ctx: ExportContext, day: String): FastStatus? = ctx.fasts
            .filter { LogicalDay.of(it.startAt, clock.zone(), ctx.profile.dayStartHour).toString() == day }
            .maxByOrNull { it.startAt }?.status

        private suspend fun workoutOn(day: String): WorkoutDto? {
            val bit = 1 shl (LocalDate.parse(day).dayOfWeek.value - 1)
            val plan = db.workoutPlanDao().all().firstOrNull { it.deletedAt == null && it.daysMask and bit != 0 }
            val log = db.workoutLogDao().all().filter {
                it.deletedAt == null && it.logicalDay == day
            }.minByOrNull { it.createdAt }
            if (plan == null && log == null) return null
            return WorkoutDto(
                planned = plan != null,
                done = log != null,
                type = (log?.type ?: plan?.type)?.name,
                minutes = log?.durationMin,
                km = log?.distanceM?.let { kotlin.math.round(it / M_PER_KM * KM_DECIMALS) / KM_DECIMALS },
            )
        }

        private suspend fun microOn(day: String): MicroDto? {
            val rows = db.microWorkoutLogDao().all().filter { it.deletedAt == null && it.logicalDay == day }
            val settings = movement.settings()
            val times = if (settings.microEnabled) {
                app.kalil.core.habits.MicroWorkouts.promptTimes(
                    settings.microPerDay,
                    settings.microStartMin,
                    settings.microEndMin,
                )
            } else {
                emptyList()
            }
            val now = clock.stamp()
            // Prompts sent so far that day (contract: {done, prompted}); a Today "+1" can push done past it.
            val sent = if (day == now.logicalDay) {
                times.count { it <= LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin) }
            } else {
                times.size
            }
            if (rows.isEmpty() && sent == 0) return null
            val done = rows.count { it.status == app.kalil.core.model.MicroStatus.DONE }
            return MicroDto(done = done, prompted = maxOf(sent, rows.size))
        }

        /** Every drink of [day] in ml (the fluid goal counts them all). */
        private suspend fun waterOn(day: String) = drinksOn(day).sumOf { it.ml }

        /**
         * One item of the day file. D4-08: a drink item names its drink — the drinks-diary row it owns (a Claude
         * drink item), or for a drinks-diary food its own item (the one with a volume); null for food.
         */
        private fun dayItem(
            item: app.kalil.data.entity.FoodItemEntity,
            meal: EntryWithItems,
            drinks: List<app.kalil.data.entity.WaterEntryEntity>,
        ): DayItem {
            val drink = drinks.firstOrNull { it.foodItemId == item.id }?.drink
                ?: drinks.firstOrNull { app.kalil.data.repo.FoodDrinkStep.ownFoodId(it) == meal.entry.id }?.drink
                    ?.takeIf { app.kalil.data.repo.FoodDrinkStep.ownItem(meal.items)?.id == item.id }
            return DayItem(item.id, item.name, item.qty, item.unit, item.grams, item.ml, item.kcal.roundToInt(), drink)
        }

        private suspend fun drinksOn(day: String) =
            db.waterEntryDao().all().filter { it.deletedAt == null && it.logicalDay == day }.sortedBy { it.loggedAt }

        private suspend fun changedDays(since: Long?): Set<String> {
            val entries = db.foodEntryDao().all()
            val byId = entries.associateBy { it.id }

            fun newer(t: Long) = since == null || t > since
            return buildSet {
                entries.filter { newer(it.updatedAt) }.forEach { add(it.logicalDay) }
                db.foodItemDao().all().filter { newer(it.updatedAt) }.forEach { i ->
                    byId[i.entryId]?.let { add(it.logicalDay) }
                }
                db.waterEntryDao().all().filter { newer(it.updatedAt) }.forEach { add(it.logicalDay) }
                db.weightEntryDao().all().filter { newer(it.updatedAt) }.forEach { add(it.logicalDay) }
                db.dayStatusDao().all().filter { newer(it.updatedAt) }.forEach { add(it.logicalDay) }
                db.workoutLogDao().all().filter { newer(it.updatedAt) }.forEach { add(it.logicalDay) }
                db.microWorkoutLogDao().all().filter { newer(it.updatedAt) }.forEach { add(it.logicalDay) }
                db.stepDayDao().all().filter { newer(it.updatedAt) }.forEach { add(it.logicalDay) }
            }
        }

        private suspend fun dayFile(day: String, entries: List<EntryWithItems>, ctx: ExportContext): DayFile {
            val target = CurrentTarget.kcal(ctx.profile, weightOn(ctx.weights, day), day, ctx.history)
            val counted = entries.filter { it.counts }
            val eaten = counted.sumOf { it.kcal }.roundToInt()
            val reviewed = ctx.messages.map { it.dedupeKey }.toSet()
            val checkIns = ctx.checkIns.groupBy { it.entryId }
            val marked = db.dayStatusDao().all().firstOrNull { it.logicalDay == day && it.deletedAt == null }
            val reading = app.kalil.core.day.DayState.of(
                marked?.rowState(),
                entries.map { it.dayEntry() },
                windows = emptyList(),
                nowMin = null,
                snackDays = 0,
            )
            val minute = LogicalDay.minuteOfDay(ctx.now.epochMillis, ctx.now.tzOffsetMin)
            val drinks = drinksOn(day)
            return DayFile(
                day = day,
                targetKcal = target,
                eatenKcal = eaten,
                proteinG = counted.sumOf { it.proteinG }.roundToInt(),
                meals = entries.map { e -> dayMeal(e, drinks, checkIns, reviewed) },
                fluidsMl = drinks.sumOf { it.ml },
                waterMl = drinks.filter { it.drink == PLAIN_WATER }.sumOf { it.ml },
                waterGoalMl = ctx.profile.waterGoalMl,
                drinks = drinks.map {
                    DrinkDto(hhmm(LogicalDay.minuteOfDay(it.loggedAt, it.tzOffsetMin)), it.drink, it.ml)
                },
                fasting = FastingDay.of(ctx.plan, day == ctx.now.logicalDay, minute, fastOn(ctx, day))?.let {
                    FastingDto(it.mode, it.window, it.status)
                },
                weightKg = db.weightEntryDao().forDay(day)?.kg,
                trendKg = WeightTrend.at(ctx.trend, LocalDate.parse(day))?.let {
                    kotlin.math.round(it * TREND_DECIMALS) / TREND_DECIMALS
                },
                steps = db.stepDayDao().all().firstOrNull { it.logicalDay == day && it.deletedAt == null }?.steps,
                workout = workoutOn(day),
                microWorkouts = microOn(day),
                // FR-E42: the target's own rule, with the day's effective state and its pending photos.
                complete = DayTarget.isComplete(
                    eaten,
                    counted.size,
                    reading.state == app.kalil.core.day.DayStateKind.COMPLETE,
                    target,
                    reading.state,
                    reading.pendingPhotos.size,
                ),
                state = reading.state?.name?.lowercase(java.util.Locale.ROOT),
                skippedMeals = reading.skipped.sortedBy { it.ordinal }.map { it.name },
                photosAwaitingDetails = reading.pendingPhotos.size,
            )
        }

        private fun dayMeal(
            e: EntryWithItems,
            drinks: List<app.kalil.data.entity.WaterEntryEntity>,
            checkIns: Map<String?, List<app.kalil.data.entity.CheckInEntity>>,
            reviewed: Set<String>,
        ) = DayMeal(
            entryId = e.entry.id,
            updatedAt = e.entry.updatedAt,
            time = hhmm(LogicalDay.minuteOfDay(e.entry.loggedAt, e.entry.tzOffsetMin)),
            slot = e.entry.mealSlot.name,
            kcal = e.kcal.roundToInt(),
            source = e.entry.source.name,
            photo = e.entry.photoPath?.let { photoPath(e) },
            items = e.items.map { dayItem(it, e, drinks) },
            offSchedule = e.entry.offSchedule,
            checkIn = checkIns[e.entry.id]?.maxByOrNull { it.loggedAt }?.reason?.name,
            claudeReviewed = "correction:${e.entry.id}" in reviewed,
            aiStatus = e.entry.aiStatus.name,
        )

        private suspend fun summary(waterGoal: Int, today: String, weights: List<WeightEntryEntity>): String {
            val end = LocalDate.parse(today)
            val rows = (SUMMARY_DAYS - 1 downTo 0).map { end.minusDays(it.toLong()).toString() }.map { day ->
                val counted = food.observeDay(day).first().filter { it.counts }
                val water = waterOn(day)
                Triple(day, counted, water)
            }
            val logged = rows.filter { it.second.isNotEmpty() }
            val avg = logged.map { r -> r.second.sumOf { it.kcal } }.average().takeIf { !it.isNaN() }?.roundToInt()
            val inRange = weights.filter { it.logicalDay >= rows.first().first }.sortedBy { it.logicalDay }
            return buildString {
                append("# Last 30 days (deterministic, generated by the app)\n\n")
                append("- Days with food logged: ${logged.size}/$SUMMARY_DAYS\n")
                append("- Average kcal on logged days: ${avg ?: "-"}\n")
                append(
                    "- Water goal met: ${rows.count {
                        it.third >= waterGoal && waterGoal > 0
                    }}/$SUMMARY_DAYS days\n",
                )
                if (inRange.size >= 2) {
                    val (first, last) = inRange.first() to inRange.last()
                    append("- Weight: ${first.kg} kg (${first.logicalDay}) → ${last.kg} kg (${last.logicalDay})\n")
                }
                append("\n| Day | kcal | protein g | water ml | meals |\n|---|---|---|---|---|\n")
                rows.reversed().forEach { (day, counted, water) ->
                    append(
                        "| $day | ${counted.sumOf {
                            it.kcal
                        }.roundToInt()} | ${counted.sumOf { it.proteinG }.roundToInt()} | $water | ${counted.size} |\n",
                    )
                }
            }
        }

        private fun reply(m: ClaudeMessageEntity) = ReplyFile(
            id = m.remoteId,
            state = m.state.name,
            feedback = m.feedback?.name,
            replyText = m.replyText,
            outcome = m.outcome?.name,
            notifiedAt = m.notifiedAt?.let {
                utc(it)
            },
            actedAt = m.actedAt?.let { utc(it) },
            updatedAt = utc(m.updatedAt),
        )

        private fun weightOn(weights: List<WeightEntryEntity>, day: String) =
            weights.filter { it.logicalDay <= day }.maxByOrNull { it.logicalDay }?.kg

        private fun monthDir(day: String) = "${day.substring(0, YEAR)}/${day.substring(YEAR + 1, MONTH)}"

        private fun photoPath(e: EntryWithItems): String {
            val day = e.entry.logicalDay
            return "photos/${monthDir(day)}/${e.entry.id}.jpg"
        }

        private fun <T> file(path: String, value: T, serializer: kotlinx.serialization.KSerializer<T>) =
            RepoFile(path, json.encodeToString(serializer, value).toByteArray())

        companion object {
            const val WEEKLY_PREFIX = "summaries/weekly/"
            const val SNAPSHOT = "snapshot/latest.json"
            private const val YEAR = 4
            private const val MONTH = 7
            private val DAY = Regex("^\\d{4}-\\d{2}-\\d{2}$")
            private const val SUMMARY_DAYS = 30
            private const val M_PER_KM = 1000.0
            private const val KM_DECIMALS = 10.0
            private const val TREND_DECIMALS = 10.0
            private const val PLAIN_WATER = "water"

            private const val MINUTES_PER_HOUR = 60
            private const val SECONDS_PER_MINUTE = 60
            private val json = Json {
                prettyPrint = true
                encodeDefaults = true
            }

            fun hhmm(min: Int) = "%02d:%02d".format(min / MINUTES_PER_HOUR, min % MINUTES_PER_HOUR)

            private fun iso(millis: Long, offsetMin: Int) =
                OffsetDateTime.ofInstant(
                    Instant.ofEpochMilli(millis),
                    ZoneOffset.ofTotalSeconds(offsetMin * SECONDS_PER_MINUTE),
                ).withNano(0).toString()

            private fun utc(millis: Long) = Instant.ofEpochMilli(millis).toString()
        }
    }
