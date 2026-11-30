package app.kalil.food

import app.kalil.core.food.bank.BankFood
import app.kalil.core.food.search.FoodSearch
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.ui.add.AddFoodViewModel
import app.kalil.ui.components.ItemSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * 007 T522 (FR-M01, A-6, A-7): one suggestion of the item name field — his row, or a bank food on its transient
 * definition ([entity]; nothing is saved by a pick). [amount] and [kcal] are its usual amount, as Add food's "+" logs.
 */
data class Suggestion(
    val entity: LibraryFoodEntity,
    val bank: BankFood?,
    val amount: FoodAmount,
    val kcal: Double,
    /** Shown under „בסיסי“ (a bank food, also one passed as its transient row only). */
    val basic: Boolean = bank != null,
) {
    val mine: Boolean get() = !basic
    val key: String get() = bank?.link ?: entity.id
}

/**
 * 007 T522 (FR-M01, A-6): the name autocomplete every item editor shares — the same [FoodSearch] as Add food over his
 * live library (no recipes: their values are the whole pot) and the bank, one index per library emission, built and
 * queried off the main thread. [bank] null = his foods only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FoodSuggest(
    private val library: LibraryRepository,
    private val bank: FoodBank?,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private class Index(
        val byId: Map<String, LibraryFoodEntity>,
        val search: FoodSearch,
        val bank: Map<String, BankFood>,
    )

    private val index: StateFlow<Index?> = combine(
        library.observeMyFoods(),
        flow { emit(runCatching { bank?.foods() }.getOrNull().orEmpty()) },
    ) { mine, foods -> mine.filter { it.totalGrams == null } to foods }
        .mapLatest { (mine, foods) ->
            withContext(Dispatchers.Default) {
                Index(
                    mine.associateBy { it.id },
                    FoodSearch(mine.map(AddFoodViewModel::searchFood), foods),
                    foods.associateBy { it.id },
                )
            }
        }
        // a database that went away (the screen closing) ends the index quietly — suggestions are never worth a crash
        .catch { }
        // built on the first suggestion (nothing is indexed until he types), then one index per library emission
        .stateIn(CoroutineScope(scope.coroutineContext + Dispatchers.Default), SharingStarted.Lazily, null)

    /** ≤ 5 rows for [query] (from 2 letters), his first; bank names in the app's language ([hebrew], 006 A-16). */
    suspend fun suggest(query: String, hebrew: Boolean): List<Suggestion> {
        if (query.isBlank()) return emptyList()
        val ix = index.filterNotNull().first()
        val hits = withContext(Dispatchers.Default) { ix.search.suggest(query, now()) }
        // 006 A-27: the usual amount in the unit he logged last ("1 יחידה בינונית", never "147 g"), as Add food shows.
        val mineIds = hits.filterIsInstance<FoodSearch.Hit.Mine>().map { it.id }
        val units = runCatching { library.lastUnits(mineIds) }.getOrDefault(emptyMap())
        return hits.mapNotNull { hit ->
            when (hit) {
                is FoodSearch.Hit.Mine -> ix.byId[hit.id]?.let { suggestion(it, null, units[it.id]) }
                is FoodSearch.Hit.Bank -> suggestion(BankFoods.transient(hit.food, hebrew), hit.food, null)
            }
        }
    }

    /** The food a kept pick points at (his live row, or the bank food's transient definition); null = gone. */
    suspend fun food(pickId: String?, bankId: String?, hebrew: Boolean): LibraryFoodEntity? = when {
        pickId != null -> library.get(pickId)
        bankId != null -> bankFood(bankId)?.let { BankFoods.transient(it, hebrew) }
        else -> null
    }

    /**
     * The bank food behind [bankId] (for promotion on log), or null — read from the bank itself, never by waiting for
     * the suggestion index (007 review R13: a log never hangs on an index that failed or never came).
     */
    suspend fun bankFood(bankId: String): BankFood? = runCatching { bank?.byId(bankId) }.getOrNull()

    /** FR-M02 / 006 FR-B11: „מתוך: שלך“, or the bank's source (his promoted row too, until he edited it). */
    suspend fun sourceOf(s: Suggestion): ItemSource {
        val linked = s.bank ?: MyFoods.bankLink(s.entity)?.let { bankFood(it) }
        return when {
            linked == null -> ItemSource.MINE
            s.mine && s.entity.origin == app.kalil.core.model.FoodOrigin.OWNER -> ItemSource.EDITED
            linked.usda -> ItemSource.USDA
            else -> ItemSource.MOH
        }
    }

    private fun suggestion(f: LibraryFoodEntity, b: BankFood?, lastUnit: String?): Suggestion? {
        val amount = MyFoods.usual(f, lastUnit)
        val kcal = AddFoodViewModel.rowKcal(f, amount) ?: return null
        return Suggestion(f, b, amount, kcal)
    }
}
