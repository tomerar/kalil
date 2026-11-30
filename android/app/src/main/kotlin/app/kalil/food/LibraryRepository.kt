package app.kalil.food

import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.bank.BankFood
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.LibraryFoodDao
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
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
     * amount also remembers it ([qty] servings or [grams], G23) for the next amount step and quick-log.
     */
    suspend fun markUsed(foodId: String, qty: Double? = null, grams: Double? = null): LibraryDelta? {
        val f = dao.get(foodId)?.takeIf { it.deletedAt == null } ?: return null
        val at = stamps.stamp(f.updatedAt)
        val remembered = qty != null || grams != null
        val row = f.copy(
            useCount = f.useCount + 1,
            lastUsedAt = clock.nowMillis(),
            updatedAt = at,
            lastQty = if (remembered) qty else f.lastQty,
            lastGrams = if (remembered) grams else f.lastGrams,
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
            // T412: a saved manual item or meal is a My food (שלי), per one serving as logged.
            origin = FoodOrigin.OWNER,
            basis = FoodBasis.PER_SERVING.stored,
            totalGrams = null,
            archivedAt = null,
            lastQty = null,
            lastGrams = null,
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

    /** The live meal (not a recipe) with this name, for "the same name updates it". */
    suspend fun mealNamed(name: String): LibraryFoodEntity? = dao.all().firstOrNull {
        it.deletedAt == null && it.isMeal && it.totalGrams == null && it.name.equals(name.trim(), ignoreCase = true)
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
            /** T408: an earlier day (yyyy-MM-dd); null = now. */
            day: String? = null,
            /** T407: the count and unit he chose ("1 serving" from the package's serving chip); null = by weight. */
            counted: Pair<Double, String>? = null,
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
        suspend fun saveFood(draft: MyFoodDraft): LibraryFoodEntity? {
            val def = draft.definition.let {
                if (it.basis == FoodBasis.PER_100G) it.copy(servingGrams = PER_100) else it
            }
            val barcode = draft.barcode?.trim()?.takeIf { it.isNotEmpty() }
            val weightless = barcode != null && def.referenceGrams == null
            if (!def.valid() || def.isRecipe || weightless) return null
            return food.transaction {
                writes.ownerFood(draft.id, def, draft.favorite) {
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
        ): LibraryFoodEntity? {
            val def = FoodDefinition.recipe(name.trim(), ingredients.map { it.toItem() }, totalCookedGrams)
                ?.takeIf { it.valid() && ingredients.none(LibraryComponent::negative) } ?: return null
            return food.transaction {
                writes.ownerFood(id, def, favorite) {
                    copy(isMeal = true, componentsJson = json.encodeToString(ingredients), barcode = null)
                }
            }
        }

        /**
         * A named meal of several items (US-L3 "Save as meal" in selection mode, T405; the My foods form): logs back
         * as its parts. The same name updates that meal (as favorites always did); [id] edits a given meal. Starred,
         * so it is one tap away in the add sheet. Null = a blank name, no items, or a negative value.
         */
        suspend fun saveMeal(
            name: String,
            items: List<LibraryComponent>,
            id: String? = null,
            favorite: Boolean = true,
        ): LibraryFoodEntity? {
            if (name.isBlank() || items.isEmpty() || items.any(LibraryComponent::negative)) return null
            val sum = items.fold(Nutrients.ZERO) { acc, i -> acc + Nutrients.of(i.toItem()) }
            val grams = items.mapNotNull { it.grams }.takeIf { it.size == items.size }?.sum()
            val def = FoodDefinition(name.trim(), FoodBasis.PER_SERVING, grams, sum)
            return food.transaction {
                val target = id ?: writes.mealNamed(name)?.id
                writes.ownerFood(target, def, favorite) {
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
                promote = Promotion(bank, hebrew),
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
        ): LogOutcome? {
            val f = get(foodId) ?: return null
            return logMyFood(f.id, usual(f), slot, entryId, day)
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
