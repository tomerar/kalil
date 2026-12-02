package app.kalil.food

import app.kalil.core.food.bank.BankFood
import app.kalil.core.food.search.FoodSearch
import app.kalil.core.food.search.SearchFood
import app.kalil.core.food.search.UsualLog
import app.kalil.core.food.search.UsualNow
import app.kalil.core.food.search.UsualPick
import app.kalil.core.layout.LifeMode
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.lifemode.LifeModeRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** 006 T505: yesterday's [slot] meal to repeat into [today]: its entries, item count and kcal. */
data class RepeatYesterday(
    val slot: MealSlot,
    val today: String,
    val entryIds: List<String>,
    val items: Int,
    val kcal: Double,
)

/** A "usual now" row ready to show: his library food or a bank basic, with the amount "+" logs and its kcal. */
sealed interface UsualFood {
    data class Mine(val food: LibraryFoodEntity) : UsualFood

    data class Basic(val food: BankFood) : UsualFood
}

/**
 * 006 T502/T504 (FR-B05, A-3, A-8, A-10): feeds `:core` [UsualNow] from the existing tables — items ⋈ entries since 60
 * days ([FoodRepository.usualRows]), each item resolved to his library row (its `libraryFoodId`, else the live row
 * `learn()`'s name rule finds; none = skipped), Sick/Break days left out, the dismissals from [DeviceLocalStore].
 */
@Singleton
class UsualNowSource
    @Inject
    constructor(
        private val food: FoodRepository,
        private val library: LibraryRepository,
        private val bank: FoodBank,
        private val lifeModes: LifeModeRepository,
        private val local: DeviceLocalStore,
        private val clock: DayClock,
    ) {
        /**
         * 006 T505 (FR-B06, A-13): yesterday's counted entries of [slot] (null = the window of now) that have no live
         * copy today yet — "כמו אתמול" as the first usual-now row. Yesterday only; null = nothing to repeat.
         */
        suspend fun repeatYesterday(slot: MealSlot?): RepeatYesterday? {
            val target = slot ?: food.slotAt(clock.nowMillis())
            // A-13 (T511): the same rule as the reminder action and Today's chip — they cannot drift apart
            val meal = food.yesterdayMeal(target)
            if (meal.isEmpty()) return null
            val today = clock.today()
            return RepeatYesterday(
                target,
                today,
                meal.map {
                    it.entry.id
                },
                meal.sumOf { it.items.size },
                meal.sumOf { it.kcal },
            )
        }

        /**
         * 007 T527 (FR-M19, A-12): his own usual-now foods for [slot] (non-archived, not dismissed), best first — what
         * the craving sheet and the meal notification offer; a bank basic never logs without a choice.
         */
        suspend fun mine(slot: MealSlot, limit: Int = UsualNow.SHOWN): List<LibraryFoodEntity> =
            picks(slot, limit).filterIsInstance<UsualFood.Mine>().map { it.food }

        /**
         * Up to [limit] rows for [slot] (null = the window of now), best first. [at] = the moment asked about (008
         * FR-E07: the window's middle on the day being closed); null = now.
         */
        suspend fun picks(slot: MealSlot?, limit: Int = UsualNow.SHOWN, at: Long? = null): List<UsualFood> {
            val now = at ?: clock.nowMillis()
            val stamp = clock.stamp(now)
            val target = slot ?: food.slotAt(now)
            val rows = food.usualRows(now - UsualNow.LOOKBACK_DAYS * DAY_MS)
            val mine = library.observeMyFoods().first() // live rows, archived ones too (B4: no DAO here)
            val byId = mine.associateBy { it.id }
            val byName = mine.filter { !it.isMeal && it.barcode == null }.groupBy { it.name.lowercase() }
            val periods = runCatching { lifeModes.periods() }.getOrDefault(emptyList())
            val excluded = rows.map { it.logicalDay }.distinct().filter { d ->
                val day = runCatching { java.time.LocalDate.parse(d) }.getOrNull() ?: return@filter false
                LifeModeRules.modeOn(day, periods) in setOf(LifeMode.SICK, LifeMode.BREAK)
            }.toSet()
            val logs = rows.mapNotNull { r ->
                val id = r.libraryFoodId?.takeIf { byId[it] != null }
                    ?: byName[r.name.lowercase()]?.firstOrNull { it.archivedAt == null }?.id
                    ?: return@mapNotNull null
                UsualLog(
                    id,
                    r.entryId,
                    r.logicalDay,
                    r.mealSlot,
                    r.loggedAt,
                    r.tzOffsetMin,
                    r.createdAt,
                    r.copiedFromId,
                    r.sourceLoggedAt,
                    r.sourceTzOffsetMin,
                )
            }.filter { byId[it.foodId]?.archivedAt == null }
            val foods = bank.foods()
            val dismissed = dismissed(local.dismissedFoods(), foods)
            val owned = FoodSearch.owned(
                mine.map { SearchFood(it.id, it.name, MyFoods.aliases(it.aliasesJson)) },
                foods,
            )
            val picks = UsualNow.pick(
                logs,
                UsualNow.Now(now, stamp.tzOffsetMin, target),
                loggingDays = rows.map { it.logicalDay }.distinct().size,
                excludedDays = excluded,
                dismissed = dismissed,
                bank = foods,
                bankOwned = owned,
                limit = limit,
            )
            return picks.mapNotNull { p ->
                when (p) {
                    is UsualPick.Food -> byId[p.foodId]?.let { UsualFood.Mine(it) }
                    is UsualPick.Bank -> UsualFood.Basic(p.food)
                }
            }
        }

        /** T511 (A-10): a bank food and his promoted row are one food — dismissed under either id, both stay away. */
        private fun dismissed(stored: Set<String>, foods: List<BankFood>): Set<String> = stored +
            foods.mapNotNull { b ->
                val promoted = BankFoods.promotedId(b.id)
                when {
                    b.id in stored -> promoted
                    promoted in stored -> b.id
                    else -> null
                }
            }

        private companion object {
            const val DAY_MS = 86_400_000L
        }
    }
