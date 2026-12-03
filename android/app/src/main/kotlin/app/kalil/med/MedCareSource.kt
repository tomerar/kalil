package app.kalil.med

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.LowIntake
import app.kalil.core.med.ProteinDay
import app.kalil.core.med.ProteinFood
import app.kalil.core.med.ProteinGap
import app.kalil.core.med.ProteinGapResult
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.day.CloseDaySource
import app.kalil.food.BankFoods
import app.kalil.food.FoodBank
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoods
import app.kalil.food.UndoEvents
import app.kalil.notify.ReminderRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** Today's low-intake line (FR-RX23/RX24): today's or yesterday's day line, or the repeated line once a week. */
enum class LowIntakeLine { DAY, YESTERDAY, REPEATED }

/**
 * 009 T570 (FR-RX21, RX23, RX24; A-9, NC-5 (a)): reads the eating side for the module's lines — the protein chips'
 * candidates and the low-intake lines. The rules are `:core`'s; targets are only read, never changed (FR-RX22).
 */
@Singleton
class MedCareSource
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val clock: DayClock,
        private val closeDay: CloseDaySource,
        private val reminders: ReminderRepository,
        private val library: LibraryRepository,
        private val bank: FoodBank,
        private val local: DeviceLocalStore,
        private val undo: UndoEvents,
    ) {
        /** The chips for the day Today shows now, or null (FR-RX21). */
        suspend fun proteinGap(day: (List<Int>) -> ProteinDay, hebrew: Boolean): ProteinGapResult? {
            val windows = db.mealWindowDao().all().filter { it.deletedAt == null }.map { it.endMin }.sorted()
            val (own, basics) = candidates(hebrew)
            return ProteinGap.suggest(day(windows), own, basics)
        }

        /** His foods (uses in 28 days, „אל תציע“) and the bank's protein-rich basics, per usual portion. */
        private suspend fun candidates(hebrew: Boolean): Pair<List<ProteinFood>, List<ProteinFood>> {
            val now = clock.nowMillis()
            val rows = food.usualRows(now - USE_DAYS * DAY_MS)
            val dismissed = local.dismissedFoods()
            val mine = library.observeMyFoods().first().filter { it.archivedAt == null && it.deletedAt == null }
            val own = mine.mapNotNull { f ->
                val item = MyFoods.item(MyFoods.definition(f), library.usual(f)) ?: return@mapNotNull null
                val uses = rows.filter { r -> r.libraryFoodId == f.id || r.name.equals(f.name, ignoreCase = true) }
                    .map { it.entryId }.distinct().size
                ProteinFood(
                    key = f.id,
                    name = f.name,
                    proteinG = item.proteinG,
                    kcal = item.kcal,
                    uses = uses,
                    dismissed = MyFoods.dismissKeys(f).any { it in dismissed },
                    estimate = false,
                )
            }
            val owned = mine.map { it.id }.toSet()
            val basics = bank.foods().filter { b -> b.id !in dismissed && BankFoods.promotedId(b.id) !in owned }
                .mapNotNull { b ->
                    val f = BankFoods.transient(b, hebrew)
                    val item = MyFoods.item(MyFoods.definition(f), MyFoods.usual(f)) ?: return@mapNotNull null
                    // Protein-rich basics only: at least a third of the portion's energy from protein.
                    if (item.kcal <= 0 || item.proteinG * KCAL_PER_G_PROTEIN < item.kcal / RICH_SHARE) {
                        return@mapNotNull null
                    }
                    ProteinFood(
                        BANK + b.id,
                        f.name,
                        item.proteinG,
                        item.kcal,
                        0,
                        dismissed = false,
                        estimate = false,
                        fromBank = true,
                    )
                }
            return own to basics
        }

        /** A chip (1 tap): his food or the basic at its usual amount into the meal of now, with Undo (P9, P10). */
        suspend fun logChip(key: String, hebrew: Boolean) {
            val slot = food.slotAt(clock.nowMillis())
            val outcome = if (key.startsWith(BANK)) {
                bank.byId(key.removePrefix(BANK))?.let { library.quickLogBank(it, hebrew, slot) }
            } else {
                library.quickLog(key, slot)
            }
            outcome?.let { undo.emit(it) }
        }

        /** FR-RX23/RX24: today after the close-day time or yesterday until noon (D9-04); the repeated line weekly. */
        suspend fun lowIntake(): LowIntakeLine? {
            val floor = db.profileDao().get()?.calorieFloorKcal?.takeIf { it > 0 } ?: return null
            val today = LocalDate.parse(clock.today())
            val nowMin = LogicalDay.minuteOfDay(clock.nowMillis(), clock.stamp().tzOffsetMin)
            val close = runCatching { reminders.closeDayMinute() }.getOrNull() ?: DEFAULT_CLOSE_MIN
            val lowDays = (1L..WEEK).map { today.minusDays(it) }.filter { low(it, floor) }.toSet() +
                setOfNotNull(today.takeIf { nowMin >= close && low(it, floor) })
            val shown = local.lowIntakeRepeatedOn()?.let { LocalDate.parse(it) }
            val repeated = LowIntake.repeated(lowDays, today, shown)
            if (repeated) local.markLowIntakeRepeated(today.toString())
            val day = listOf(today, today.minusDays(1)).firstOrNull { d ->
                val reading = closeDay.read(d.toString()).reading
                LowIntake.of(d, today, nowMin, close, counted(d), floor, reading, clock.dayStartHour())
            }
            return when {
                repeated || shown == today -> LowIntakeLine.REPEATED
                day == null -> null
                day == today -> LowIntakeLine.DAY
                else -> LowIntakeLine.YESTERDAY
            }
        }

        /** The close-day sheet's header (FR-RX23): the line for [day], or null. */
        suspend fun lowIntakeOn(day: String): LowIntakeLine? {
            val floor = db.profileDao().get()?.calorieFloorKcal?.takeIf { it > 0 } ?: return null
            val today = LocalDate.parse(clock.today())
            val nowMin = LogicalDay.minuteOfDay(clock.nowMillis(), clock.stamp().tzOffsetMin)
            val close = runCatching { reminders.closeDayMinute() }.getOrNull() ?: DEFAULT_CLOSE_MIN
            val d = LocalDate.parse(day)
            val reading = closeDay.read(day).reading
            val low = LowIntake.of(d, today, nowMin, close, counted(d), floor, reading, clock.dayStartHour())
            return if (!low) {
                null
            } else if (d == today) {
                LowIntakeLine.DAY
            } else {
                LowIntakeLine.YESTERDAY
            }
        }

        private suspend fun low(day: LocalDate, floor: Int): Boolean {
            val data = closeDay.read(day.toString())
            if (data.reading.state == null && !data.hasEntries) return false // a day with no data is not a low day
            return LowIntake.lowDay(counted(day), floor, data.reading)
        }

        private suspend fun counted(day: LocalDate): Int =
            food.observeDay(day.toString()).first().filter { it.counts }.sumOf { it.kcal }.roundToInt()

        private companion object {
            const val DAY_MS = 86_400_000L
            const val USE_DAYS = 28
            const val WEEK = 6L
            const val DEFAULT_CLOSE_MIN = 21 * 60
            const val BANK = "bank:"
            const val KCAL_PER_G_PROTEIN = 4.0
            const val RICH_SHARE = 3.0
        }
    }
