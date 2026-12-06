package app.kalil.food

import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.bank.BankFood
import app.kalil.core.food.library.NameKey
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.LibraryFoodDao
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.Promotion
import app.kalil.data.repo.WriteClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
    /** T420b: the count as logged ("4 piece") — a Claude meal saved as My food logs back with it. */
    val qty: Double? = null,
    val unit: String? = null,
) {
    fun toItem() = NutritionItem(name, grams, kcal, proteinG, carbsG, fatG, null)

    fun negative() = kcal < 0 || proteinG < 0 || carbsG < 0 || fatG < 0 || (grams ?: 0.0) < 0

    companion object {
        /** A logged item as a meal or recipe part (selection mode "Save as meal", T405). */
        fun of(item: FoodItemEntity) =
            LibraryComponent(
                item.name,
                item.grams,
                item.kcal,
                item.proteinG,
                item.carbsG,
                item.fatG,
                qty = item.qty,
                unit = item.unit,
            )
    }
}

/**
 * One library change made by a food write (G20 `libraryDeltas`): the row before ([before] null = created) and the
 * row as written. Undo puts [before] back only while the row is still exactly [written]; if something changed it
 * since, only its use count goes back (never a lost update, SM-F-16).
 */
data class LibraryDelta(val foodId: String, val before: LibraryFoodEntity?, val written: LibraryFoodEntity)

/** 007 T520 (A-1): what "save to My foods" makes — one food, or a meal of several parts. */
enum class SaveShape { ITEM, MEAL }

/** 007 T520 (D-69): "שמור כחדש" (a free " (n)" name when taken) or "עדכן אותו" (an [LibraryWrites.updatable] row). */
sealed interface SaveMode {
    data object New : SaveMode

    data class Update(val id: String) : SaveMode
}

/**
 * 007 A-9: one "save to My foods" — the one writer's input. One part = a food per serving as logged (or, with
 * [barcode], per 100 g from its grams, A-2); several = a meal that logs back as its parts.
 */
data class OwnerSave(
    val name: String,
    val parts: List<LibraryComponent>,
    val mode: SaveMode = SaveMode.New,
    /** FR-M13: saving never stars, except a meal saved from selection (1.5.0 behaviour kept). */
    val star: Boolean = false,
    /** A-2: the barcode a not-found scan carried — the food is saved per 100 g with it (its grams are required). */
    val barcode: String? = null,
) {
    val shape: SaveShape get() = if (parts.size > 1) SaveShape.MEAL else SaveShape.ITEM
}

/** 007 A-10: a live, non-archived row with the same [NameKey]; A-1 says whether update is offered. */
data class SaveClash(val row: LibraryFoodEntity, val canUpdate: Boolean)

/**
 * The library side of a food write (B4): run inside FoodRepository's write transaction, so find-or-create and
 * `useCount + 1` are atomic with the entry (SM-F-16) and every change comes back as a [LibraryDelta] for Undo.
 * With [LibraryRepository] and restore, the only writer of `library_food` (architecture test).
 */
@Suppress("TooManyFunctions") // with LibraryRepository, the one writer of library_food (B4)
class LibraryWrites(
    private val dao: LibraryFoodDao,
    private val stamps: WriteClock,
    private val clock: DayClock,
) {
    /**
     * Remembers an item exactly as the owner confirmed/corrected it (FR-005), so the same name is suggested with
     * those values next time. One live row per name: find-or-create inside the caller's transaction.
     */
    @Suppress("CyclomaticComplexMethod") // the rules of which rows a log may teach (FR-005, T412, A-1), in one place
    suspend fun learn(item: NewItem): LibraryDelta {
        // Never overwrite a packaged product (barcode rows are per 100 g) — review P4 #2.
        val existing = named(item.name)
        // T412: the owner's own food (My foods) is his definition — a log only counts as a use, never rewrites it.
        if (existing?.origin == FoodOrigin.OWNER) {
            return markUsed(existing.id) ?: LibraryDelta(existing.id, existing, existing)
        }
        // 006 A-1 (Goldfish #1): a row with a basis (per 100 g, his portions) or a bank link is a definition too —
        // a later log of the same name only counts a use and remembers its grams, never rewrites the values.
        if (existing != null && (existing.basis != null || MyFoods.bankLink(existing) != null)) {
            val grams = item.grams?.takeIf { it > 0 && MyFoods.definition(existing).referenceGrams != null }
            val used = if (grams != null) markUsed(existing.id, grams = grams) else markUsed(existing.id)
            return used ?: LibraryDelta(existing.id, existing, existing)
        }
        val now = clock.nowMillis()
        val row = (existing ?: blank(item.name, now)).copy(
            updatedAt = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE),
            // 006 A-14: Claude's English name is kept as an alias (search finds it by either name).
            aliasesJson = MyFoods.withAlias(existing?.aliasesJson ?: "[]", item.nameEn, item.name),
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

    /**
     * The live food (no meal, no product) [name] means: its own name first, else one of its names (T511: "Apple" from
     * Claude is his promoted „תפוח“; a `bank:` link is never a name).
     */
    private suspend fun named(name: String): LibraryFoodEntity? {
        val rows = dao.all().filter { it.deletedAt == null && !it.isMeal && it.barcode == null }
        return rows.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: rows.firstOrNull { f -> MyFoods.visibleAliases(f).any { it.equals(name, ignoreCase = true) } }
    }

    /**
     * `useCount + 1` of a live library food (a tombstone is never revived); null when it is gone. A log with an
     * amount also remembers it ([qty] servings or [grams], G23) for the next amount step and quick-log. [unarchive]
     * (007 review R2) brings an archived row back — he uses it again; the delta's Undo archives it again.
     */
    suspend fun markUsed(
        foodId: String,
        qty: Double? = null,
        grams: Double? = null,
        unarchive: Boolean = false,
    ): LibraryDelta? {
        val f = dao.get(foodId)?.takeIf { it.deletedAt == null } ?: return null
        val at = stamps.stamp(f.updatedAt)
        val remembered = qty != null || grams != null
        val row = f.copy(
            useCount = f.useCount + 1,
            lastUsedAt = clock.nowMillis(),
            updatedAt = at,
            lastQty = if (remembered) qty else f.lastQty,
            lastGrams = if (remembered) grams else f.lastGrams,
            archivedAt = if (unarchive) null else f.archivedAt,
        )
        dao.upsert(row)
        return LibraryDelta(row.id, f, row)
    }

    /**
     * T420b (G10 Replace): the inverse of an earlier [learn] of [name] whose delta is gone (Undo is in memory only) —
     * one use less; a learned food nobody uses any more is removed. The owner's own foods and products are never
     * touched. Null = no such learned food.
     */
    suspend fun forget(name: String): LibraryDelta? {
        val f = named(name)?.takeIf { it.origin != FoodOrigin.OWNER } ?: return null
        val at = stamps.stamp(f.updatedAt)
        val uses = (f.useCount - 1).coerceAtLeast(0)
        val row = f.copy(useCount = uses, updatedAt = at, deletedAt = if (uses == 0) at else null)
        dao.upsert(row)
        return LibraryDelta(row.id, f, row)
    }

    /**
     * The inverse of [learn] / [markUsed] / [forget] (Undo, G20), with a new stamp. A row still as written (apart from
     * its stamp) gets [LibraryDelta.before] back; one changed since only gets its use count back.
     */
    suspend fun revert(delta: LibraryDelta) {
        val row = dao.get(delta.foodId) ?: return
        val at = stamps.stamp(row.updatedAt)
        val back = when {
            row.copy(updatedAt = 0) != delta.written.copy(updatedAt = 0) -> {
                val change = delta.written.useCount - (delta.before?.useCount ?: 0)
                row.copy(useCount = (row.useCount - change).coerceAtLeast(0))
            }
            delta.before == null -> row.copy(deletedAt = at)
            else -> delta.before
        }
        dao.upsert(back.copy(updatedAt = at))
    }

    /**
     * 006 T503 (FR-B07, A-2, A-4, A-16): the first log of bank food [bank] makes it his own row — id
     * `nameUUIDFromBytes("bank:<id>")` (two installs that promoted it merge into one row), per 100 g, the bank's
     * portions
     * and name in the app's language ([hebrew]), the other language and the bank's aliases + the `bank:` link in
     * aliases, origin LEARNED, and this log's amount. Promoting again counts a use, unarchives an archived row and
     * revives a tombstone (an Undone first log) as the bank food. Runs inside FoodRepository's log transaction; the
     * delta is its Undo.
     */
    suspend fun promote(bank: BankFood, hebrew: Boolean, qty: Double?, grams: Double?): LibraryDelta {
        val id = BankFoods.promotedId(bank.id)
        val existing = dao.get(id)
        val now = clock.nowMillis()
        val remembered = qty != null || grams != null
        val row = if (existing != null && existing.deletedAt == null) {
            existing.copy(
                updatedAt = stamps.stamp(existing.updatedAt),
                deletedAt = null,
                archivedAt = null,
                useCount = existing.useCount + 1,
                lastUsedAt = now,
                lastQty = if (remembered) qty else existing.lastQty,
                lastGrams = if (remembered) grams else existing.lastGrams,
            )
        } else {
            // T511: a tombstone comes back as the bank food (the values logBank just logged), never its old values.
            BankFoods.transient(bank, hebrew).copy(
                createdAt = existing?.createdAt ?: now,
                updatedAt = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE),
                useCount = 1,
                lastUsedAt = now,
                lastQty = qty,
                lastGrams = grams,
            )
        }
        dao.upsert(row)
        return LibraryDelta(row.id, existing, row)
    }

    /**
     * 007 A-10: the live, non-archived row whose name is the same [NameKey] as [name] (rows of every kind clash; A-1
     * decides what is offered). Null = no clash. `learn()`'s name match differs on purpose (case only, foods only).
     */
    suspend fun clash(name: String, shape: SaveShape): SaveClash? {
        val key = NameKey.of(name).takeIf { it.isNotEmpty() } ?: return null
        val row = dao.all().firstOrNull { it.deletedAt == null && it.archivedAt == null && NameKey.of(it.name) == key }
        return row?.let { SaveClash(it, updatable(it, shape)) }
    }

    /**
     * 007 A-1 / D-69: "עדכן אותו" only over the owner's own row of the same shape — an item over a per-serving food
     * with no barcode, no portions and no bank link; a meal over a meal (not a recipe). Every other row (LEARNED,
     * bank-linked, product, per 100 g, with portions, a recipe) is never overwritten by a save.
     */
    fun updatable(row: LibraryFoodEntity, shape: SaveShape): Boolean = row.origin == FoodOrigin.OWNER &&
        row.deletedAt == null &&
        when (shape) {
            SaveShape.ITEM ->
                !row.isMeal &&
                    row.totalGrams == null &&
                    row.barcode == null &&
                    MyFoods.portions(row.servingsJson).isEmpty() &&
                    MyFoods.bankLink(row) == null &&
                    (row.basis == null || row.basis == FoodBasis.PER_SERVING.stored)
            SaveShape.MEAL -> row.isMeal && row.totalGrams == null
        }

    /**
     * 007 T520 (FR-M11, A-1, A-9, D-69): the one "save to My foods" writer (manual entry, selection, the quick-calories
     * snackbar). [SaveMode.New] never overwrites — a taken name gets the first free " (n)"; [SaveMode.Update] writes
     * only over an [updatable] row (else null, nothing written) and keeps its id, name, star, use count, aliases and
     * link. [used] = it is saved with a log (use count + 1). Null = nothing saved (blank name, no parts, a negative or
     * out-of-range value, a barcode without grams). The delta is its Undo.
     */
    suspend fun saveOwner(save: OwnerSave, used: Boolean): LibraryDelta? {
        val def = ownerDefinition(save) ?: return null
        val target = when (val m = save.mode) {
            SaveMode.New -> null
            is SaveMode.Update -> dao.get(m.id)?.takeIf { updatable(it, save.shape) } ?: return null
        }
        val name = target?.name ?: freeName(save.name)
        val now = clock.nowMillis()
        val meal = save.shape == SaveShape.MEAL
        val row = ownerFood(target?.id, def.copy(name = name), favorite = true.takeIf { save.star }) {
            copy(
                isMeal = meal,
                componentsJson = if (meal) json.encodeToString(save.parts) else null,
                barcode = save.barcode ?: barcode,
                useCount = if (used) useCount + 1 else useCount,
                lastUsedAt = if (used) now else lastUsedAt,
                archivedAt = null,
            )
        } ?: return null
        return LibraryDelta(row.id, target, row)
    }

    /** 007 A-32: [name], or its first free " (n)" among the live, non-archived rows ([NameKey]). */
    suspend fun freeName(name: String): String {
        val taken = dao.all().filter { it.deletedAt == null && it.archivedAt == null }.map { NameKey.of(it.name) }
            .toSet()
        return NameKey.freeName(name) { it in taken }
    }

    /**
     * 007 A-33 (review R5): restores archived food [id]. When a live food now has its name, it comes back under the
     * first free " (n)" (never two live rows with one name, no merge). Null = gone. The delta is its Undo (archived,
     * with its own name, again).
     */
    suspend fun restore(id: String): LibraryDelta? {
        val f = dao.get(id)?.takeIf { it.deletedAt == null } ?: return null
        val row = f.copy(archivedAt = null, name = freeName(f.name), updatedAt = stamps.stamp(f.updatedAt))
        dao.upsert(row)
        return LibraryDelta(row.id, f, row)
    }

    private fun ownerDefinition(save: OwnerSave): FoodDefinition? {
        val parts = save.parts
        if (save.name.isBlank() || parts.isEmpty() || parts.any(LibraryComponent::negative)) return null
        val sum = parts.fold(Nutrients.ZERO) { acc, i -> acc + Nutrients.of(i.toItem()) }
        val grams = parts.mapNotNull { it.grams }.takeIf { it.size == parts.size }?.sum()
        val barcode = save.barcode?.trim()?.takeIf { it.isNotEmpty() }
        val def = if (barcode != null) {
            // A-2: per 100 g from the item's grams (values × 100 / grams); no grams = refused, nothing written.
            val g = grams?.takeIf { it > 0 && save.shape == SaveShape.ITEM } ?: return null
            FoodDefinition(
                save.name.trim(),
                FoodBasis.PER_100G,
                LibraryRepository.PER_100,
                sum * (LibraryRepository.PER_100 / g),
            )
        } else {
            FoodDefinition(save.name.trim(), FoodBasis.PER_SERVING, grams, sum)
        }
        return def.takeIf { save.shape == SaveShape.MEAL || it.check().ok }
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
            basis = FoodBasis.PER_100G.stored,
            totalGrams = null,
            archivedAt = null, // scanned and logged again: he uses it
        )
        dao.upsert(row)
        return row
    }

    suspend fun setFavorite(id: String, favorite: Boolean) {
        val f = dao.get(id) ?: return
        dao.upsert(f.copy(favorite = favorite, updatedAt = stamps.stamp(f.updatedAt)))
    }

    /**
     * T412: creates or updates the owner's food (origin OWNER). [id] null = new; an id that is gone = null. Use
     * count, last use and (unless [favorite] is given) the star stay.
     */
    suspend fun ownerFood(
        id: String?,
        def: FoodDefinition,
        favorite: Boolean?,
        shape: LibraryFoodEntity.() -> LibraryFoodEntity,
    ): LibraryFoodEntity? {
        val existing = id?.let { dao.get(it)?.takeIf { f -> f.deletedAt == null } ?: return null }
        val row = (existing ?: blank(def.name, clock.nowMillis())).copy(
            updatedAt = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE),
            name = def.name.trim(),
            servingGrams = def.servingGrams,
            kcalPerServing = def.values.kcal,
            proteinG = def.values.proteinG,
            carbsG = def.values.carbsG,
            fatG = def.values.fatG,
            basis = def.basis.stored,
            servingsJson = MyFoods.portionsJson(def.portions),
            totalGrams = def.totalGrams,
            origin = FoodOrigin.OWNER,
            favorite = favorite ?: existing?.favorite ?: false,
        ).shape()
        dao.upsert(row)
        return row
    }

    suspend fun rename(id: String, name: String): Boolean {
        val f = dao.get(id)?.takeIf { it.deletedAt == null } ?: return false
        dao.upsert(f.copy(name = name.trim(), updatedAt = stamps.stamp(f.updatedAt)))
        return true
    }

    /** Archive ≠ delete (G23): hidden from recents, search and My foods; past entries keep their values. */
    suspend fun setArchived(id: String, archived: Boolean): Boolean {
        val f = dao.get(id)?.takeIf { it.deletedAt == null } ?: return false
        val at = stamps.stamp(f.updatedAt)
        dao.upsert(f.copy(archivedAt = if (archived) clock.nowMillis() else null, updatedAt = at))
        return true
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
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
@Suppress("TooManyFunctions") // the My foods API (T412/T413/T415) lives with the library's one write path (B4)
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

        /** T464: every live food's portion names, by food id (a logged count shows its name only while listed). */
        fun observePortionNames(): Flow<Map<String, Set<String>>> = dao.observeLive().map { foods ->
            foods.associate { f -> f.id to MyFoods.portions(f.servingsJson).map { it.name }.toSet() }
        }

        /**
         * Logs a library food/meal as a new entry now and bumps its use count, in one transaction. [entryId] is
         * created once by the screen (SavedStateHandle), so a repeated tap or a retry never logs twice (SM-F-05).
         * Null when the food is gone (deleted meanwhile).
         */
        suspend fun log(foodId: String, slot: MealSlot? = null, entryId: String = DayClock.newId()): LogOutcome? {
            val f = dao.get(foodId)?.takeIf { it.deletedAt == null } ?: return null
            // T415: a recipe's values are the whole pot — one tap logs its usual amount, never the pot.
            if (f.totalGrams != null) return logMyFood(f.id, usual(f), slot, entryId)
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
                    qty = it.qty,
                    unit = it.unit,
                )
            }
            return food.log(LogRequest(FoodSource.LIBRARY, items, slot, entryId = entryId, usedFoodId = f.id))
        }

        /** 012 T629 (A-20): each live My-foods meal's name, by id (a logged meal's group label in Food). */
        fun observeMealNames(): Flow<Map<String, String>> = dao.observeLive().map { foods ->
            foods.filter { it.isMeal }.associate { it.id to it.name }
        }

        /** 007 A-10: the clash a save of [name] as [shape] would meet (null = none). Read only. */
        suspend fun clash(name: String, shape: SaveShape): SaveClash? = writes.clash(name, shape)

        /**
         * 007 T520 (FR-M11, A-9): "save to My foods" on its own (selection, the quick-calories snackbar) — the one
         * writer in its own transaction, one journal group (the change bar undoes it). Null = nothing saved.
         */
        suspend fun saveOwner(save: OwnerSave, used: Boolean = false): LibraryDelta? =
            food.transaction { writes.saveOwner(save, used) }

        /** D-94: where a log through the library on a closed day leaves its ask (011 review R7). */
        val dayLockAsks: app.kalil.data.journal.DayLockAsks get() = food.changes.dayLockAsks

        suspend fun byBarcode(barcode: String): LibraryFoodEntity? = dao.byBarcode(barcode)

        /** 007 T521 (A-11): the meal a picker opens with ([FoodRepository.preselect]). */
        suspend fun preselect(given: MealSlot?, day: String? = null): MealSlot = food.preselect(given, day)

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
            /** T408: an earlier day (yyyy-MM-dd); null = now. */
            day: String? = null,
            /** T407: the count and unit he chose ("1 serving" from the package's serving chip); null = by weight. */
            counted: Pair<Double, String>? = null,
            /** 007 review R2: an archived product he scans and logs is his again (1.5.0), in this transaction. */
            unarchive: Boolean = false,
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
                    qty = counted?.first,
                    unit = counted?.second,
                )
            val request = LogRequest(
                source,
                listOf(item),
                slot,
                day = day,
                entryId = entryId,
                usedFoodId = f.id,
                usedGrams = grams, // G23: the next scan of this product starts at this amount
                unarchiveUsed = unarchive,
            )
            return food.log(request)
        }

        suspend fun setFavorite(id: String, favorite: Boolean) = food.transaction { writes.setFavorite(id, favorite) }

        /** T412 My foods: every live food, archived ones too; the screen filters with [MyFoodFilter]. */
        fun observeMyFoods(): Flow<List<LibraryFoodEntity>> = dao.observeLive()

        /** A live (not deleted) food; archived ones too. */
        suspend fun get(id: String): LibraryFoodEntity? = dao.get(id)?.takeIf { it.deletedAt == null }

        /**
         * T412/T413: saves the owner's food from the form (per 100 g or per portion, named portions, a barcode from
         * the label). Null = nothing saved: invalid values ([FoodDefinition.check]), a blank name, a barcode without
         * a weight (the scan shows it per 100 g), or [MyFoodDraft.id] is gone.
         */
        suspend fun saveFood(draft: MyFoodDraft, asNew: Boolean = false): LibraryFoodEntity? {
            val def = draft.definition.let {
                if (it.basis == FoodBasis.PER_100G) it.copy(servingGrams = PER_100) else it
            }
            val barcode = draft.barcode?.trim()?.takeIf { it.isNotEmpty() }
            val weightless = barcode != null && def.referenceGrams == null
            if (!def.valid() || def.isRecipe || weightless) return null
            return food.transaction {
                // 007 R5 (FR-M12): „שמור כחדש“ after the clash question — the first free " (n)"
                val named = if (asNew) def.copy(name = writes.freeName(def.name)) else def
                writes.ownerFood(draft.id, named, draft.favorite) {
                    copy(isMeal = false, componentsJson = null, barcode = barcode ?: this.barcode)
                }
            }
        }

        /**
         * T415: a recipe from its ingredients and the total cooked weight (G23, [FoodDefinition.recipe]); values are
         * for the whole pot, logged by grams or by share. [id] null = new. Null = nothing saved.
         */
        suspend fun saveRecipe(
            id: String?,
            name: String,
            ingredients: List<LibraryComponent>,
            totalCookedGrams: Double,
            favorite: Boolean? = null,
            asNew: Boolean = false,
        ): LibraryFoodEntity? {
            val def = FoodDefinition.recipe(name.trim(), ingredients.map { it.toItem() }, totalCookedGrams)
                ?.takeIf { it.valid() && ingredients.none(LibraryComponent::negative) } ?: return null
            return food.transaction {
                val named = if (asNew) def.copy(name = writes.freeName(def.name)) else def
                writes.ownerFood(id, named, favorite) {
                    copy(isMeal = true, componentsJson = json.encodeToString(ingredients), barcode = null)
                }
            }
        }

        /**
         * A named meal of several items (the My foods form): logs back as its parts. [id] edits a given meal; null =
         * a new one (007 A-9: a taken name never updates silently — selection asks first, [saveOwner]). Null = a blank
         * name, no items, or a negative value.
         */
        suspend fun saveMeal(
            name: String,
            items: List<LibraryComponent>,
            id: String? = null,
            favorite: Boolean = true,
            asNew: Boolean = false,
        ): LibraryFoodEntity? {
            if (name.isBlank() || items.isEmpty() || items.any(LibraryComponent::negative)) return null
            val sum = items.fold(Nutrients.ZERO) { acc, i -> acc + Nutrients.of(i.toItem()) }
            val grams = items.mapNotNull { it.grams }.takeIf { it.size == items.size }?.sum()
            val def = FoodDefinition(name.trim(), FoodBasis.PER_SERVING, grams, sum)
            return food.transaction {
                val named = if (asNew) def.copy(name = writes.freeName(def.name)) else def
                writes.ownerFood(id, named, favorite) {
                    copy(isMeal = true, componentsJson = json.encodeToString(items), barcode = null)
                }
            }
        }

        /** Renames a food; false when the name is blank or the food is gone. */
        suspend fun rename(id: String, name: String): Boolean =
            name.isNotBlank() && food.transaction { writes.rename(id, name) }

        /** Archive / restore (G23). False when the food is gone. */
        suspend fun setArchived(id: String, archived: Boolean): Boolean =
            food.transaction { writes.setArchived(id, archived) }

        /** 007 A-33: restore through the clash rule ([LibraryWrites.restore]); the change bar undoes it. */
        suspend fun restore(id: String): LibraryDelta? = food.transaction { writes.restore(id) }

        /**
         * T412 amount step: logs [amount] of a My food (grams, servings, a named portion, a recipe share; a meal ×
         * servings) as a new entry, with `useCount + 1` and the remembered amount (G23) in the same transaction.
         * [entryId] is made once by the screen (SM-F-05). Null when the food is gone or the amount can't be computed.
         */
        suspend fun logMyFood(
            foodId: String,
            amount: FoodAmount,
            slot: MealSlot? = null,
            entryId: String = DayClock.newId(),
            day: String? = null,
            eatenAt: Long? = null,
        ): LogOutcome? {
            val f = get(foodId) ?: return null
            val items = if (f.isMeal && f.totalGrams == null) {
                mealItems(f, amount)
            } else {
                MyFoods.item(MyFoods.definition(f), amount)?.let { listOf(it) }
            }?.takeIf { it.isNotEmpty() } ?: return null
            val grams = items.mapNotNull { it.grams }.takeIf { it.size == items.size }?.sum()
            val (qty, lastGrams) = MyFoods.remembered(amount, grams)
            // T407: one food keeps its count and unit ("2 slice"); a meal's parts are each by weight.
            val counted = MyFoods.counted(amount).takeIf { items.size == 1 }
            val newItems = items.map {
                NewItem(
                    it.name,
                    it.grams,
                    it.kcal,
                    it.proteinG,
                    it.carbsG,
                    it.fatG,
                    ItemOrigin.LIBRARY,
                    null,
                    f.id,
                    qty = counted?.first,
                    unit = counted?.second,
                )
            }
            val request = LogRequest(
                FoodSource.LIBRARY,
                newItems,
                slot,
                day = day,
                eatenAt = eatenAt,
                entryId = entryId,
                usedFoodId = f.id,
                usedQty = qty,
                usedGrams = lastGrams,
            )
            return food.log(request)
        }

        /**
         * 006 T503 (A-2): logs [amount] of bank food [bank]. The first log makes it his row inside the same transaction
         * ([LogRequest.promote]; Undo tombstones it); while his live row exists, it is a plain My-food log of that row.
         * [hebrew] = the app's language now (the promoted row's name, A-16). Null when the amount can't be computed.
         */
        suspend fun logBank(
            bank: BankFood,
            hebrew: Boolean,
            amount: FoodAmount,
            slot: MealSlot? = null,
            entryId: String = DayClock.newId(),
            day: String? = null,
        ): LogOutcome? {
            val existing = dao.get(BankFoods.promotedId(bank.id))
            if (existing != null && existing.deletedAt == null && existing.archivedAt == null) {
                return logMyFood(existing.id, amount, slot, entryId, day)
            }
            val f = existing?.takeIf { it.deletedAt == null } ?: BankFoods.transient(bank, hebrew)
            val item = MyFoods.item(MyFoods.definition(f), amount) ?: return null
            val (qty, lastGrams) = MyFoods.remembered(amount, item.grams)
            val counted = MyFoods.counted(amount)
            val newItem = NewItem(
                f.name,
                item.grams,
                item.kcal,
                item.proteinG,
                item.carbsG,
                item.fatG,
                ItemOrigin.LIBRARY,
                null,
                f.id,
                qty = counted?.first,
                unit = counted?.second,
            )
            val request = LogRequest(
                FoodSource.LIBRARY,
                listOf(newItem),
                slot,
                day = day,
                entryId = entryId,
                usedQty = qty,
                usedGrams = lastGrams,
                promote = listOf(Promotion(bank, hebrew, qty, lastGrams)),
            )
            return food.log(request)
        }

        /** 006 A-2: a bank food at its usual amount (its main portion) — "+" on a bank row, in one tap. */
        suspend fun quickLogBank(
            bank: BankFood,
            hebrew: Boolean,
            slot: MealSlot? = null,
            entryId: String = DayClock.newId(),
            day: String? = null,
        ): LogOutcome? {
            val live = dao.get(BankFoods.promotedId(bank.id))?.takeIf { it.deletedAt == null && it.archivedAt == null }
            val amount = live?.let { usual(it) } ?: MyFoods.usual(BankFoods.transient(bank, hebrew))
            return logBank(bank, hebrew, amount, slot, entryId, day)
        }

        /** 006 A-27: the unit of each listed food's newest live item, from one query ("+" and the row's text agree). */
        suspend fun lastUnits(ids: Collection<String>): Map<String, String> =
            if (ids.isEmpty()) emptyMap() else food.lastUnits(ids)

        /** T407 (G23): the amount the amount step opens with and "+" logs — the last one, in its own unit. */
        suspend fun usual(f: LibraryFoodEntity): FoodAmount = MyFoods.usual(f, food.lastUnitOf(f.id))

        /**
         * T407 "+" quick-log (US-L4): [foodId] at its usual amount in one tap, into [slot] on [day] (null = now).
         * Null when the food is gone or the amount can't be computed.
         */
        suspend fun quickLog(
            foodId: String,
            slot: MealSlot? = null,
            entryId: String = DayClock.newId(),
            day: String? = null,
            /** 008 A-2: when he ate it (the close-day sheet: the window's middle); null = now. */
            eatenAt: Long? = null,
        ): LogOutcome? {
            val f = get(foodId) ?: return null
            return logMyFood(f.id, usual(f), slot, entryId, day, eatenAt)
        }

        /** A saved meal × servings (or a share): every part scaled; grams scale by the meal's total weight. */
        private fun mealItems(f: LibraryFoodEntity, amount: FoodAmount): List<NutritionItem>? {
            val parts = components(f).ifEmpty {
                listOf(LibraryComponent(f.name, f.servingGrams, f.kcalPerServing, f.proteinG, f.carbsG, f.fatG))
            }
            val total = parts.mapNotNull { it.grams }.takeIf { it.size == parts.size }?.sum()
            val k = when (amount) {
                is FoodAmount.Servings -> amount.count
                is FoodAmount.Share -> amount.fraction
                is FoodAmount.Grams -> total?.takeIf { it > 0 }?.let { amount.grams / it }
                is FoodAmount.Portion -> null
            }?.takeIf { it.isFinite() && it > 0 } ?: return null
            return parts.map {
                val v = Nutrients.of(it.toItem()) * k
                NutritionItem(it.name, it.grams?.times(k), v.kcal, v.proteinG, v.carbsG, v.fatG, null)
            }
        }

        private fun FoodDefinition.valid() = name.isNotBlank() && check().ok

        /**
         * Remembers an item exactly as the owner confirmed/corrected it (FR-005). Food writes learn inside their own
         * transaction ([LogRequest.learn]); this is for a standalone correction.
         */
        suspend fun learn(item: NewItem) {
            food.transaction { writes.learn(item) }
        }

        fun components(f: LibraryFoodEntity): List<LibraryComponent> =
            f.componentsJson?.let {
                runCatching { json.decodeFromString<List<LibraryComponent>>(it) }.getOrNull()
            }.orEmpty()

        companion object {
            const val RECENTS = 12
            const val PER_100 = 100.0
            private val json = Json { ignoreUnknownKeys = true }
        }
    }
