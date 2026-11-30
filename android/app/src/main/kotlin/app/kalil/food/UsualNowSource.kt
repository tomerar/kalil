package app.kalil.food

import app.kalil.core.food.bank.BankFood
import app.kalil.core.food.search.FoodSearchText
import app.kalil.core.food.search.UsualLog
import app.kalil.core.food.search.UsualNow
import app.kalil.core.food.search.UsualPick
import app.kalil.core.layout.LifeMode
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.LibraryFoodDao
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.lifemode.LifeModeRepository
import javax.inject.Inject
import javax.inject.Singleton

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
        private val dao: LibraryFoodDao,
        private val bank: FoodBank,
        private val lifeModes: LifeModeRepository,
        private val local: DeviceLocalStore,
        private val clock: DayClock,
    ) {
        /** Up to [limit] rows for [slot] (null = the window of now), best first. */
        suspend fun picks(slot: MealSlot?, limit: Int = UsualNow.SHOWN): List<UsualFood> {
            val now = clock.nowMillis()
            val stamp = clock.stamp(now)
            val target = slot ?: food.slotAt(now)
            val rows = food.usualRows(now - UsualNow.LOOKBACK_DAYS * DAY_MS)
            val library = dao.all().filter { it.deletedAt == null }
            val byId = library.associateBy { it.id }
            val byName = library.filter { !it.isMeal && it.barcode == null }.groupBy { it.name.lowercase() }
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
            val dismissed = local.dismissedFoods()
            val names = library.map { FoodSearchText.normalize(it.name) }.toSet()
            val owned = library.mapNotNull { MyFoods.bankLink(it) }.toSet() +
                foods.filter {
                    FoodSearchText.normalize(it.nameHe) in names ||
                        FoodSearchText.normalize(it.nameEn) in names
                }
                    .map { it.id }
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
