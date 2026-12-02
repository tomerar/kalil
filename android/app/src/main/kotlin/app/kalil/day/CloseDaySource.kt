package app.kalil.day

import app.kalil.core.day.CloseDay
import app.kalil.core.day.DayReading
import app.kalil.core.day.DayState
import app.kalil.core.day.KnownMeal
import app.kalil.core.day.RoughSize
import app.kalil.core.day.SizeChip
import app.kalil.core.day.SizeSample
import app.kalil.core.day.YesterdayEntry
import app.kalil.core.habits.WindowSpec
import app.kalil.core.layout.LifeMode
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.domain.CurrentTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.roundToInt

/** The known meal of a row (FR-E07): „כמו אתמול · 520“ (yesterday's entry ids) or „כמו בדרך כלל: X · 420“. */
sealed interface KnownOption {
    val kcal: Int

    data class Yesterday(val entryIds: List<String>, override val kcal: Int) : KnownOption

    data class Usual(val foodId: String, val name: String, override val kcal: Int) : KnownOption
}

/** One open meal: its rough sizes (FR-E30) and its known meal. */
data class OpenMeal(val slot: MealSlot, val sizes: List<SizeChip>, val known: KnownOption?)

/** One photo waiting for details (FR-E26): its meal, time (minute of day), file and sizes. */
data class PendingItem(
    val entryId: String,
    val slot: MealSlot,
    val minute: Int,
    val photoPath: String?,
    val missing: Boolean,
    val sizes: List<SizeChip>,
)

/** What the close-day sheet and notification know about a logical day. */
data class CloseDayData(
    val day: String,
    val today: Boolean,
    val yesterday: Boolean,
    val reading: DayReading,
    val open: List<OpenMeal>,
    val pending: List<PendingItem>,
    val hasEntries: Boolean,
    val windowSlots: Set<MealSlot>,
)

/**
 * 008 FR-E01…E09, FR-E26, FR-E30: one reading of a day for the close-day sheet (and the notification, T549) — the
 * open meals with their sizes and known meal, the photos waiting, the day's state. Pure rules in `:core`.
 */
class CloseDaySource
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val clock: DayClock,
        private val photos: app.kalil.food.PhotoStore? = null,
        private val usual: app.kalil.food.UsualNowSource? = null,
        private val library: app.kalil.food.LibraryRepository? = null,
    ) {
        @OptIn(ExperimentalCoroutinesApi::class)
        fun observe(day: String): Flow<CloseDayData> =
            combine(food.observeDay(day), db.dayStatusDao().observeDay(day)) { _, _ -> }.mapLatest { read(day) }

        suspend fun read(day: String): CloseDayData {
            val today = clock.today()
            val date = LocalDate.parse(day)
            val isToday = day == today
            val windows = windows()
            val entries = food.observeDay(day).first()
            val row = db.dayStatusDao().byDay(day)?.takeIf { it.deletedAt == null }
            val nowMin = if (isToday) LogicalDay.minuteOfDay(clock.nowMillis(), clock.stamp().tzOffsetMin) else null
            val snackDays = db.foodEntryDao().snackDays(date.minusDays(SNACK_WINDOW).toString(), day)
            val missing = entries.associate { e -> e.entry.id to (e.entry.photoPath?.let { !exists(it) } ?: false) }
            val reading = DayState.of(
                row?.rowState(),
                entries.map { it.dayEntry(missing[it.entry.id] == true) },
                windows,
                nowMin?.let { rel(it) },
                snackDays,
            )
            val sizes = sizesFor(date)
            val byId = entries.associateBy { it.entry.id }
            return CloseDayData(
                day = day,
                today = isToday,
                yesterday = date == LocalDate.parse(today).minusDays(1),
                reading = reading,
                open = reading.open.map { slot -> OpenMeal(slot, sizes(slot), known(date, slot, windows)) },
                pending = reading.pendingPhotos.map { p ->
                    val e = byId[p.id]?.entry
                    PendingItem(
                        p.id,
                        p.slot,
                        e?.let { LogicalDay.minuteOfDay(it.loggedAt, it.tzOffsetMin) } ?: 0,
                        e?.photoPath,
                        p.photoMissing,
                        sizes(p.slot),
                    )
                },
                hasEntries = entries.isNotEmpty(),
                windowSlots = windows.map { it.slot }.toSet(),
            )
        }

        /** A-2: today → the middle of [slot]'s window, never after now; an earlier day → null (noon back-fill). */
        suspend fun eatenAt(day: String, slot: MealSlot): Long? {
            if (day != clock.today()) return null
            val w = windows().firstOrNull { it.slot == slot } ?: return null
            val now = clock.nowMillis()
            val nowMin = rel(LogicalDay.minuteOfDay(now, clock.stamp().tzOffsetMin))
            val minute = CloseDay.eatenAtMinute(w.copy(startMin = rel(w.startMin), endMin = rel(w.endMin)), nowMin)
            return minOf(at(day, minute), now)
        }

        /** Minutes since the logical day's start, so windows after midnight compare right. */
        private fun rel(m: Int) = Math.floorMod(m - DAY_START_MIN, DAY) + DAY_START_MIN

        private fun at(day: String, minute: Int): Long {
            val date = LocalDate.parse(day).plusDays((minute / DAY).toLong())
            val m = minute % DAY
            return date.atTime(LocalTime.of(m / HOUR, m % HOUR)).atZone(clock.zone()).toInstant().toEpochMilli()
        }

        private suspend fun windows(): List<WindowSpec> = db.mealWindowDao().all()
            .filter { it.deletedAt == null }
            .map { WindowSpec(it.mealSlot, it.startMin, it.endMin) }
            .sortedBy { rel(it.startMin) }

        /** A-14: a pending photo whose file is gone (no store at hand = not checked). */
        private fun exists(path: String): Boolean = photos?.file(path)?.isFile ?: true

        private suspend fun sizesFor(date: LocalDate): (MealSlot) -> List<SizeChip> {
            val from = date.minusDays(RoughSize.WINDOW_DAYS)
            val samples = db.foodEntryDao().sizeRows(from.toString(), date.toString()).map {
                SizeSample(
                    LocalDate.parse(it.logicalDay),
                    it.mealSlot,
                    it.kcal.roundToInt(),
                    it.source,
                    it.aiStatus == AiStatus.NONE || it.aiStatus == AiStatus.CONFIRMED,
                )
            }
            val periods = db.lifeModeDao().all().filter { it.deletedAt == null }.map {
                app.kalil.core.lifemode.LifeModePeriod(
                    it.mode,
                    LocalDate.parse(it.startDay),
                    it.plannedEndDay?.let(LocalDate::parse),
                    it.endedDay?.let(LocalDate::parse),
                )
            }
            val paused = generateSequence(from) { it.plusDays(1) }.takeWhile { it < date }
                .filter { LifeModeRules.modeOn(it, periods) in setOf(LifeMode.SICK, LifeMode.BREAK) }
                .toSet()
            val target = target(date.toString())
            return { slot -> RoughSize.sizes(slot, date, samples, target, paused) }
        }

        /** The kcal target of [day] (0 without a profile). */
        suspend fun target(day: String): Int {
            val profile = db.profileDao().get() ?: return 0
            val weight = db.weightEntryDao().all().filter { it.deletedAt == null }.maxByOrNull { it.logicalDay }?.kg
            return CurrentTarget.kcal(profile, weight, day, db.targetHistoryDao().all())
        }

        /** FR-E07: yesterday's counted non-estimate meal not copied yet, else his own top usual pick at the window. */
        private suspend fun known(date: LocalDate, slot: MealSlot, windows: List<WindowSpec>): KnownOption? {
            val day = date.toString()
            val shown = food.observeDay(day).first()
            val copied = shown.mapNotNull { it.entry.copiedFromId }.toSet()
            val before = food.observeDay(date.minusDays(1).toString()).first()
                .filter { it.entry.mealSlot == slot && it.entry.id !in copied }
            val pick = CloseDay.knownMeal(before.map { it.yesterday() }, emptyList())
            if (pick is KnownMeal.Yesterday) {
                val ids = before.filter { it.counts && it.entry.source != FoodSource.ESTIMATE }.map { it.entry.id }
                return KnownOption.Yesterday(ids, pick.kcal)
            }
            val w = windows.firstOrNull { it.slot == slot }
            return w?.let { usualAt(day, slot, rel(w.startMin) + Math.floorMod(w.endMin - w.startMin, DAY) / 2) }
        }

        /** FR-E07: his own top usual pick (never a bank basic) at [minute] of [day], at its usual amount. */
        private suspend fun usualAt(day: String, slot: MealSlot, minute: Int): KnownOption.Usual? {
            val source = usual ?: return null
            val lib = library ?: return null
            val mine = runCatching { source.picks(slot, USUAL_LOOK, at(day, minute)) }.getOrDefault(emptyList())
                .filterIsInstance<app.kalil.food.UsualFood.Mine>().firstOrNull() ?: return null
            return app.kalil.ui.add.AddFoodViewModel.rowKcal(mine.food, lib.usual(mine.food))
                ?.let { KnownOption.Usual(mine.food.id, mine.food.name, it.roundToInt()) }
        }

        private fun EntryWithItems.yesterday() = YesterdayEntry(kcal.roundToInt(), entry.source, entry.aiStatus)

        private companion object {
            const val SNACK_WINDOW = 7L
            const val USUAL_LOOK = 3
            const val DAY = 24 * 60
            const val HOUR = 60
            const val DAY_START_MIN = LogicalDay.DEFAULT_DAY_START_HOUR * 60
        }
    }
