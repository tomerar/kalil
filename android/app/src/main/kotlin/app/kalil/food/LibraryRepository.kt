package app.kalil.food

import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.LibraryFoodDao
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** One component of a saved meal (library_food.componentsJson). */
@Serializable
data class LibraryComponent(
    val name: String,
    val grams: Double? = null,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

/**
 * One library change made by a food write (G20 `libraryDeltas`): the row before ([before] null = created) and the
 * row as written. Undo puts [before] back only while the row is still exactly [written]; if something changed it
 * since, only its use count goes back (never a lost update, SM-F-16).
 */
data class LibraryDelta(val foodId: String, val before: LibraryFoodEntity?, val written: LibraryFoodEntity)

/**
 * The library side of a food write (B4): run inside FoodRepository's write transaction, so find-or-create and
 * `useCount + 1` are atomic with the entry (SM-F-16) and every change comes back as a [LibraryDelta] for Undo.
 * With [LibraryRepository] and restore, the only writer of `library_food` (architecture test).
 */
class LibraryWrites(
    private val dao: LibraryFoodDao,
    private val stamps: WriteClock,
    private val clock: DayClock,
) {
    /**
     * Remembers an item exactly as the owner confirmed/corrected it (FR-005), so the same name is suggested with
     * those values next time. One live row per name: find-or-create inside the caller's transaction.
     */
    suspend fun learn(item: NewItem): LibraryDelta {
        // Never overwrite a packaged product (barcode rows are per 100 g) — review P4 #2.
        val existing = dao.all().firstOrNull {
            it.deletedAt == null && !it.isMeal && it.barcode == null && it.name.equals(item.name, ignoreCase = true)
        }
        val now = clock.nowMillis()
        val row = (existing ?: blank(item.name, now)).copy(
            updatedAt = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE),
            servingGrams = item.grams,
            kcalPerServing = item.kcal,
            proteinG = item.proteinG,
            carbsG = item.carbsG,
            fatG = item.fatG,
            lastUsedAt = now,
            useCount = (existing?.useCount ?: 0) + 1,
        )
        dao.upsert(row)
        return LibraryDelta(row.id, existing, row)
    }

    /** `useCount + 1` of a live library food (a tombstone is never revived); null when it is gone. */
    suspend fun markUsed(foodId: String): LibraryDelta? {
        val f = dao.get(foodId)?.takeIf { it.deletedAt == null } ?: return null
        val at = stamps.stamp(f.updatedAt)
        val row = f.copy(useCount = f.useCount + 1, lastUsedAt = clock.nowMillis(), updatedAt = at)
        dao.upsert(row)
        return LibraryDelta(row.id, f, row)
    }

    /** The inverse of [learn] / [markUsed] (Undo, G20), with a new stamp. */
    suspend fun revert(delta: LibraryDelta) {
        val row = dao.get(delta.foodId) ?: return
        val at = stamps.stamp(row.updatedAt)
        val back = when {
            row != delta.written -> row.copy(useCount = (row.useCount - 1).coerceAtLeast(0))
            delta.before == null -> row.copy(deletedAt = at)
            else -> delta.before
        }
        dao.upsert(back.copy(updatedAt = at))
    }

    /** Find-or-create the named favorite meal; the same name updates it. */
    suspend fun favorite(name: String, parts: List<LibraryComponent>, json: Json): LibraryFoodEntity {
        val existing = dao.all().firstOrNull { it.deletedAt == null && it.name.equals(name.trim(), ignoreCase = true) }
        val now = clock.nowMillis()
        val row = (existing ?: blank(name, now)).copy(
            updatedAt = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE),
            servingGrams = parts.mapNotNull { it.grams }.takeIf { it.size == parts.size }?.sum(),
            kcalPerServing = parts.sumOf { it.kcal },
            proteinG = parts.sumOf { it.proteinG },
            carbsG = parts.sumOf { it.carbsG },
            fatG = parts.sumOf { it.fatG },
            isMeal = parts.size > 1,
            componentsJson = if (parts.size > 1) json.encodeToString(parts) else null,
            favorite = true,
            lastUsedAt = now,
            useCount = (existing?.useCount ?: 0) + 1,
        )
        dao.upsert(row)
        return row
    }

    /** Find-or-create a packaged product by barcode, values per 100 g (FR-007). */
    suspend fun product(barcode: String, name: String, per100: LibraryComponent): LibraryFoodEntity {
        val existing = dao.byBarcode(barcode)
        val row = (existing ?: blank(name, clock.nowMillis())).copy(
            updatedAt = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE),
            name = name,
            barcode = barcode,
            servingGrams = LibraryRepository.PER_100,
            kcalPerServing = per100.kcal,
            proteinG = per100.proteinG,
            carbsG = per100.carbsG,
            fatG = per100.fatG,
        )
        dao.upsert(row)
        return row
    }

    suspend fun setFavorite(id: String, favorite: Boolean) {
        val f = dao.get(id) ?: return
        dao.upsert(f.copy(favorite = favorite, updatedAt = stamps.stamp(f.updatedAt)))
    }

    private fun blank(name: String, now: Long) = LibraryFoodEntity(
        DayClock.newId(),
        now,
        now,
        null,
        name.trim(),
        kcalPerServing = 0.0,
        proteinG = 0.0,
        carbsG = 0.0,
        fatG = 0.0,
    )
}

/**
 * The owner's own foods and meals (FR-005, T039): favorites, recents, search, re-log in ≤ 2 taps
 * (SC-001), use counts that order suggestions, and corrected values preferred next time. Every log goes through
 * [FoodRepository] (B4): the entry, `useCount + 1` and the Undo snapshot are one transaction.
 */
@Singleton
class LibraryRepository
    @Inject
    constructor(
        private val dao: LibraryFoodDao,
        private val food: FoodRepository,
        private val clock: DayClock,
    ) {
        private val writes = LibraryWrites(dao, food.writeClock, clock)

        fun observeFavorites(): Flow<List<LibraryFoodEntity>> = dao.observeFavorites()

        fun observeRecents(limit: Int = RECENTS): Flow<List<LibraryFoodEntity>> = dao.observeRecents(limit)

        fun search(query: String): Flow<List<LibraryFoodEntity>> = dao.search(query.trim())

        /**
         * Logs a library food/meal as a new entry now and bumps its use count, in one transaction. [entryId] is
         * created once by the screen (SavedStateHandle), so a repeated tap or a retry never logs twice (SM-F-05).
         * Null when the food is gone (deleted meanwhile).
         */
        suspend fun log(foodId: String, slot: MealSlot? = null, entryId: String = DayClock.newId()): LogOutcome? {
            val f = dao.get(foodId)?.takeIf { it.deletedAt == null } ?: return null
            val items = components(f).ifEmpty {
                listOf(LibraryComponent(f.name, f.servingGrams, f.kcalPerServing, f.proteinG, f.carbsG, f.fatG))
            }.map {
                NewItem(
                    it.name,
                    it.grams,
                    it.kcal,
                    it.proteinG,
                    it.carbsG,
                    it.fatG,
                    ItemOrigin.LIBRARY,
                    libraryFoodId = f.id,
                )
            }
            return food.log(LogRequest(FoodSource.LIBRARY, items, slot, entryId = entryId, usedFoodId = f.id))
        }

        /** Saves a logged entry as a favorite meal (or updates the same-named one). */
        suspend fun saveAsFavorite(entry: EntryWithItems, name: String): LibraryFoodEntity {
            val parts = entry.items.map {
                LibraryComponent(it.name, it.grams, it.kcal, it.proteinG, it.carbsG, it.fatG)
            }
            return food.transaction { writes.favorite(name, parts, json) }
        }

        suspend fun byBarcode(barcode: String): LibraryFoodEntity? = dao.byBarcode(barcode)

        /** Saves/updates a packaged product per 100 g, keyed by barcode (FR-007). */
        suspend fun saveProduct(barcode: String, name: String, per100: LibraryComponent): LibraryFoodEntity =
            food.transaction { writes.product(barcode, name, per100) }

        /**
         * Logs [grams] of a per-serving library food (scaled linearly), with `useCount + 1`, in one transaction.
         * Null when the food is gone or deleted (SM-F-16: a tombstone is never logged).
         */
        suspend fun logAmount(
            foodId: String,
            grams: Double,
            slot: MealSlot? = null,
            source: FoodSource = FoodSource.BARCODE,
            entryId: String = DayClock.newId(),
        ): LogOutcome? {
            val f = dao.get(foodId)?.takeIf { it.deletedAt == null } ?: return null
            val base = f.servingGrams?.takeIf { it > 0 } ?: return null
            val k = grams / base
            val item =
                NewItem(
                    f.name,
                    grams,
                    f.kcalPerServing * k,
                    f.proteinG * k,
                    f.carbsG * k,
                    f.fatG * k,
                    ItemOrigin.BARCODE,
                    libraryFoodId = f.id,
                )
            return food.log(LogRequest(source, listOf(item), slot, entryId = entryId, usedFoodId = f.id))
        }

        suspend fun setFavorite(id: String, favorite: Boolean) = food.transaction { writes.setFavorite(id, favorite) }

        /**
         * Remembers an item exactly as the owner confirmed/corrected it (FR-005). Food writes learn inside their own
         * transaction ([LogRequest.learn]); this is for a standalone correction.
         */
        suspend fun learn(item: NewItem) {
            food.transaction { writes.learn(item) }
        }

        /** Owner's foods for the AI prompt (contracts/ai-food-analysis.md: up to 30 library hints). */
        suspend fun hints(limit: Int = HINTS): List<LibraryFoodEntity> = dao.topByUse(limit)

        fun components(f: LibraryFoodEntity): List<LibraryComponent> =
            f.componentsJson?.let {
                runCatching { json.decodeFromString<List<LibraryComponent>>(it) }.getOrNull()
            }.orEmpty()

        companion object {
            const val RECENTS = 12
            const val HINTS = 30
            const val PER_100 = 100.0
            private val json = Json { ignoreUnknownKeys = true }
        }
    }
