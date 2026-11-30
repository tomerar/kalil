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
            val now = clock.stamp()
            val target = slot ?: food.slotAt(now.epochMillis)
            val today = now.logicalDay
            val yesterday = java.time.LocalDate.parse(today).minusDays(1).toString()
            val copied = food.observeDay(today).first().mapNotNull { it.entry.copiedFromId }.toSet()
            val meal = food.observeDay(yesterday).first()
                .filter { it.counts && it.entry.mealSlot == target && it.entry.id !in copied }
                .sortedBy { it.entry.loggedAt }
            if (meal.isEmpty()) return null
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

        /** Up to [limit] rows for [slot] (null = the window of now), best first. */
        suspend fun picks(slot: MealSlot?, limit: Int = UsualNow.SHOWN): List<UsualFood> {
            val now = clock.nowMillis()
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
            // T511 (A-10): a bank food and his promoted row are one food — dismissed under either id, both stay away.
            val stored = local.dismissedFoods()
            val dismissed = stored + foods.mapNotNull { b ->
                val promoted = BankFoods.promotedId(b.id)
                when {
                    b.id in stored -> promoted
                    promoted in stored -> b.id
                    else -> null
                }
            }
            val owned = FoodSearch.owned(mine.map { SearchFood(it.id, it.name, MyFoods.aliases(it.aliasesJson)) }, foods)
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

        private companion object {
            const val DAY_MS = 86_400_000L
        }
    }
