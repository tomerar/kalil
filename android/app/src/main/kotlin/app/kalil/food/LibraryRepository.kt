package app.kalil.food

import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.LibraryFoodDao
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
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
 * The owner's own foods and meals (FR-005, T039): favorites, recents, search, re-log in ≤ 2 taps
 * (SC-001), use counts that order suggestions, and corrected values preferred next time.
 */
@Singleton
class LibraryRepository
    @Inject
    constructor(
        private val dao: LibraryFoodDao,
        private val food: FoodRepository,
        private val clock: DayClock,
    ) {
        fun observeFavorites(): Flow<List<LibraryFoodEntity>> = dao.observeFavorites()

        fun observeRecents(limit: Int = RECENTS): Flow<List<LibraryFoodEntity>> = dao.observeRecents(limit)

        fun search(query: String): Flow<List<LibraryFoodEntity>> = dao.search(query.trim())

        /** Logs a library food/meal as a new entry now; bumps use count. Returns the entry id. */
        suspend fun log(foodId: String, slot: MealSlot? = null): String? {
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
            val entryId = food.log(FoodSource.LIBRARY, items, slot)
            markUsed(f)
            return entryId
        }

        /** Saves a logged entry as a favorite meal (or updates the same-named one). */
        suspend fun saveAsFavorite(entry: EntryWithItems, name: String): LibraryFoodEntity {
            val now = clock.nowMillis()
            val parts = entry.items.map {
                LibraryComponent(it.name, it.grams, it.kcal, it.proteinG, it.carbsG, it.fatG)
            }
            val existing = dao.all().firstOrNull {
                it.deletedAt == null &&
                    it.name.equals(name.trim(), ignoreCase = true)
            }
            val row = (
                existing
                    ?: LibraryFoodEntity(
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
            )
                .copy(
                    updatedAt = now,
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

        suspend fun byBarcode(barcode: String): LibraryFoodEntity? = dao.byBarcode(barcode)

        /** Saves/updates a packaged product per 100 g, keyed by barcode (FR-007). */
        suspend fun saveProduct(barcode: String, name: String, per100: LibraryComponent): LibraryFoodEntity {
            val now = clock.nowMillis()
            val existing = dao.byBarcode(barcode)
            val row = (
                existing
                    ?: LibraryFoodEntity(
                        DayClock.newId(),
                        now,
                        now,
                        null,
                        name,
                        kcalPerServing = 0.0,
                        proteinG = 0.0,
                        carbsG = 0.0,
                        fatG = 0.0,
                    )
            )
                .copy(
                    updatedAt = now,
                    name = name,
                    barcode = barcode,
                    servingGrams = PER_100,
                    kcalPerServing = per100.kcal,
                    proteinG = per100.proteinG,
                    carbsG = per100.carbsG,
                    fatG = per100.fatG,
                )
            dao.upsert(row)
            return row
        }

        /** Logs [grams] of a per-serving library food (scaled linearly). Returns the entry id. */
        suspend fun logAmount(
            foodId: String,
            grams: Double,
            slot: MealSlot? = null,
            source: FoodSource = FoodSource.BARCODE,
        ): String? {
            val f = dao.get(foodId) ?: return null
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
            val id = food.log(source, listOf(item), slot)
            markUsed(f)
            return id
        }

        suspend fun setFavorite(id: String, favorite: Boolean) {
            val f = dao.get(id) ?: return
            dao.upsert(f.copy(favorite = favorite, updatedAt = clock.nowMillis()))
        }

        /**
         * Remembers an item exactly as the owner confirmed/corrected it (FR-005), so the same name is
         * suggested with those values next time and sent to the AI as a hint.
         */
        suspend fun learn(item: NewItem) {
            val now = clock.nowMillis()
            // Never overwrite a packaged product (barcode rows are per 100 g) — review P4 #2.
            val existing = dao.all().firstOrNull {
                it.deletedAt == null &&
                    !it.isMeal &&
                    it.barcode == null &&
                    it.name.equals(item.name, ignoreCase = true)
            }
            val row = (
                existing
                    ?: LibraryFoodEntity(
                        DayClock.newId(),
                        now,
                        now,
                        null,
                        item.name,
                        kcalPerServing = 0.0,
                        proteinG = 0.0,
                        carbsG = 0.0,
                        fatG = 0.0,
                    )
            )
                .copy(
                    updatedAt = now,
                    servingGrams = item.grams,
                    kcalPerServing = item.kcal,
                    proteinG = item.proteinG,
                    carbsG = item.carbsG,
                    fatG = item.fatG,
                    lastUsedAt = now,
                    useCount = (existing?.useCount ?: 0) + 1,
                )
            dao.upsert(row)
        }

        /** Owner's foods for the AI prompt (contracts/ai-food-analysis.md: up to 30 library hints). */
        suspend fun hints(limit: Int = HINTS): List<LibraryFoodEntity> = dao.topByUse(limit)

        fun components(f: LibraryFoodEntity): List<LibraryComponent> =
            f.componentsJson?.let {
                runCatching { json.decodeFromString<List<LibraryComponent>>(it) }.getOrNull()
            }.orEmpty()

        private suspend fun markUsed(f: LibraryFoodEntity) {
            val now = clock.nowMillis()
            dao.upsert(f.copy(useCount = f.useCount + 1, lastUsedAt = now, updatedAt = now))
        }

        companion object {
            const val RECENTS = 12
            const val HINTS = 30
            const val PER_100 = 100.0
            private val json = Json { ignoreUnknownKeys = true }
        }
    }
