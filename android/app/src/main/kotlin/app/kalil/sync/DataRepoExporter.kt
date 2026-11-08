package app.kalil.sync

import app.kalil.backup.BackupService
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.Language
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.Stamp
import app.kalil.data.settings.SettingsStore
import app.kalil.domain.CurrentTarget
import app.kalil.food.PhotoStore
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
@Serializable data class DayItem(val id: String, val name: String, val grams: Double? = null, val kcal: Int)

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
    val checkIn: String? = null,
    val claudeReviewed: Boolean,
    /** NONE/PENDING/PROPOSED/CONFIRMED/FAILED — only NONE/CONFIRMED count in eatenKcal. */
    val aiStatus: String,
)

/** contracts/data-repo-layout.md › Day file. Fields for later stories stay null until they ship. */
@Serializable
data class DayFile(
    val day: String,
    val targetKcal: Int,
    val eatenKcal: Int,
    val proteinG: Int,
    val meals: List<DayMeal>,
    val waterMl: Int,
    val waterGoalMl: Int,
    val fasting: String? = null,
    val weightKg: Double? = null,
    val trendKg: Double? = null,
    val steps: Int? = null,
    val workout: WorkoutDto? = null,
    val microWorkouts: MicroDto? = null,
    val complete: Boolean,
)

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
    /** 002 FR-D09: the life mode now (Claude adapts its tone); absent = Normal. */
    val lifeMode: LifeModeDto? = null,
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
    val waterMl: Int,
    val waterGoalMl: Int,
    val mealsLogged: Int,
    val pendingPhotos: Int,
    val lastMealAt: String? = null,
)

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
    ) {
        /** Reads the movement settings (stored in the reminder rows); no state of its own. */
        private val movement = app.kalil.movement.MovementRepository(db, clock)

        /** Files changed since [sinceMillis] (null = everything), plus profile/state/summary always. */
        suspend fun export(sinceMillis: Long?): List<RepoFile> {
            val profile = db.profileDao().get() ?: return emptyList()
            val s = settings.current()
            val now = clock.stamp()
            val weights = db.weightEntryDao().all().filter { it.deletedAt == null }
            val history = db.targetHistoryDao().all()
            val target = CurrentTarget.kcal(profile, weights.maxByOrNull { it.logicalDay }?.kg, now.logicalDay, history)
            val messages = db.claudeMessageDao().all()
            val files = mutableListOf(file("profile.json", profileFile(profile, target), ProfileFile.serializer()))
            val days =
                changedDays(sinceMillis) + now.logicalDay + LocalDate.parse(now.logicalDay).minusDays(1).toString()
            for (day in days.toSortedSet()) {
                val entries = food.observeDay(day).first()
                val dayTarget = CurrentTarget.kcal(profile, weightOn(weights, day), day, history)
                val dayFile = dayFile(day, entries, profile.waterGoalMl, dayTarget, messages)
                files += file("days/${monthDir(day)}/$day.json", dayFile, DayFile.serializer())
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
            messages.filter { it.state.name != "NEW" && (sinceMillis == null || it.updatedAt > sinceMillis) }
                .forEach { files += file("replies/${it.remoteId}.json", reply(it), ReplyFile.serializer()) }
            val snapshotDue = s.lastSnapshotPushAt == null || now.epochMillis - s.lastSnapshotPushAt >= DAY_MILLIS
            if (snapshotDue) files += RepoFile(SNAPSHOT, backup.exportJson().toByteArray())
            return files.distinctBy { it.path } // one file per path per commit (review M2)
        }

        private suspend fun profileFile(profile: ProfileEntity, target: Int): ProfileFile {
            val windows = db.mealWindowDao().all().filter { it.deletedAt == null }.sortedBy { it.startMin }
            val quiet = app.kalil.notify.ReminderRepository(db, clock).quietHours()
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
                notificationIntensity = profile.notificationIntensity.name,
                dayStartHour = profile.dayStartHour,
                timezone = clock.zone().id,
                mealWindows = windows.map { WindowDto(it.mealSlot.name, hhmm(it.startMin), hhmm(it.endMin)) },
                quietHours = QuietDto(hhmm(quiet.startMin), hhmm(quiet.endMin)),
                dailySummaryAt = hhmm(app.kalil.core.messages.DailySummaryTime.minuteOfDay(quiet)),
                lifeMode = app.kalil.lifemode.LifeModeRepository(db, clock).open()?.let {
                    LifeModeDto(it.mode.name, it.startDay, it.plannedEndDay, it.note)
                },
            )
        }

        private fun photoFiles(entries: List<EntryWithItems>, since: Long?): List<RepoFile> = entries
            .filter { it.entry.photoPath != null && (since == null || it.entry.updatedAt > since) }
            .mapNotNull { e ->
                photos.file(e.entry.photoPath!!).takeIf { it.exists() }?.let { RepoFile(photoPath(e), it.readBytes()) }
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
                waterMl = waterOn(now.logicalDay),
                waterGoalMl = profile.waterGoalMl,
                mealsLogged = counted.size,
                pendingPhotos = today.count {
                    it.entry.aiStatus == AiStatus.PENDING ||
                        it.entry.aiStatus == AiStatus.PROPOSED
                },
                lastMealAt = counted.maxByOrNull {
                    it.entry.loggedAt
                }?.let { iso(it.entry.loggedAt, it.entry.tzOffsetMin) },
            )
        }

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

        private suspend fun waterOn(day: String) =
            db.waterEntryDao().all().filter { it.deletedAt == null && it.logicalDay == day }.sumOf { it.ml }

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

        private suspend fun dayFile(
            day: String,
            entries: List<EntryWithItems>,
            waterGoal: Int,
            target: Int,
            messages: List<ClaudeMessageEntity>,
        ): DayFile {
            val counted = entries.filter { it.counts }
            val reviewed = messages.map { it.dedupeKey }.toSet()
            return DayFile(
                day = day,
                targetKcal = target,
                eatenKcal = counted.sumOf { it.kcal }.roundToInt(),
                proteinG = counted.sumOf { it.proteinG }.roundToInt(),
                meals = entries.map { e ->
                    DayMeal(
                        entryId = e.entry.id,
                        updatedAt = e.entry.updatedAt,
                        time = hhmm(LogicalDay.minuteOfDay(e.entry.loggedAt, e.entry.tzOffsetMin)),
                        slot = e.entry.mealSlot.name,
                        kcal = e.kcal.roundToInt(),
                        source = e.entry.source.name,
                        photo = e.entry.photoPath?.let { photoPath(e) },
                        items = e.items.map { DayItem(it.id, it.name, it.grams, it.kcal.roundToInt()) },
                        offSchedule = e.entry.offSchedule,
                        claudeReviewed = "correction:${e.entry.id}" in reviewed,
                        aiStatus = e.entry.aiStatus.name,
                    )
                },
                waterMl = waterOn(day),
                waterGoalMl = waterGoal,
                weightKg = db.weightEntryDao().forDay(day)?.kg,
                steps = db.stepDayDao().all().firstOrNull { it.logicalDay == day && it.deletedAt == null }?.steps,
                workout = workoutOn(day),
                microWorkouts = microOn(day),
                complete =
                    db.dayStatusDao().all().firstOrNull { it.logicalDay == day && it.deletedAt == null }?.markedComplete
                        ?: false,
            )
        }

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
            private const val SUMMARY_DAYS = 30
            private const val M_PER_KM = 1000.0
            private const val KM_DECIMALS = 10.0
            private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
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
