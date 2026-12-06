package app.kalil.data.repo

import app.kalil.core.food.DrinkCatalog
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.WaterEntryEntity

/** T414b: one drink to log from the drinks diary (cup, "+ last", "other…", notification, widget). */
data class DrinkRequest(
    /** G12 code (unknown → other). */
    val drink: String,
    val ml: Int,
    /** The drink's name in his language — the linked food item is called this (G13). */
    val name: String,
    /** The water row's id; a fixed one (a notification firing, B7/NEW-13) logs it once only. */
    val id: String = DayClock.newId(),
    /** An earlier day (from Today's ‹ day ›): placed at noon of that day, like a back-filled meal. */
    val day: String? = null,
    /** His values per 100 ml (G12 owner overrides); default = the catalog. */
    val catalog: DrinkCatalog = DrinkCatalog(),
)

/** T414c: a drink as he left it in the timeline editor; [time] null = the moment is kept. */
data class DrinkEdit(
    val drink: String,
    val ml: Int,
    val name: String,
    val time: java.time.LocalTime? = null,
    val catalog: DrinkCatalog = DrinkCatalog(),
)

/** T420b (G13): the drinks a Claude import wrote for its drink items — what its Undo must reverse. */
internal data class ItemDrinks(
    val created: List<String> = emptyList(),
    /** His hand-logged drinks as they were before "לקשר?" linked them to an item. */
    val linkedBefore: List<WaterEntryEntity> = emptyList(),
    /** The drinks-diary food of a linked drink, soft-deleted so its calories don't count twice. */
    val unlinkedFoodIds: List<String> = emptyList(),
)

/** CR-19 / CR2-01: the plain-water rows a meal write added ([created]) and his rows it took over ([linkedBefore]). */
internal data class PlainWater(
    val created: List<String> = emptyList(),
    val linkedBefore: List<WaterEntryEntity> = emptyList(),
)

/** What [FoodRepository.logDrink] did. */
sealed interface DrinkOutcome {
    data class Logged(val undo: app.kalil.food.UndoEvent.WaterLogged, val foodEntryId: String?) : DrinkOutcome

    /** This id was already logged (a second notification tap, a redelivered broadcast): nothing written. */
    data object AlreadySaved : DrinkOutcome
}

/**
 * G13, drink side (B4): the water row and the linked food entry of a caloric drink, written together. Runs only
 * inside [FoodRepository]'s write transaction; deletes go through [FoodRepository]'s soft delete, which cascades to
 * every water row linked to the entry, so both sides always go and come back together.
 */
@Suppress("TooManyFunctions") // G13: every drink-side step of the one food write path (B4) lives here
internal class FoodDrinkStep(
    db: KalilDatabase,
    private val clock: DayClock,
    private val writeClock: WriteClock,
) {
    private val water = db.waterEntryDao()
    private val entries = db.foodEntryDao()
    private val items = db.foodItemDao()

    /** The new water row, and for a caloric drink its food entry (slot = the meal at that time, else SNACK). */
    suspend fun log(r: DrinkRequest, placedAt: Long, slotAt: suspend (Long) -> MealSlot): DrinkOutcome {
        if (water.get(r.id) != null) return DrinkOutcome.AlreadySaved
        val s = clock.stamp(placedAt)
        val day = r.day ?: s.logicalDay
        val code = DrinkCatalog.code(r.drink)
        val at = writeClock.stamp()
        val food = r.catalog.foodItem(code, r.ml.toDouble(), r.name)?.let {
            val slot = slotAt(placedAt).takeUnless { it == MealSlot.OTHER } ?: MealSlot.SNACK
            newFood(s.epochMillis, s.tzOffsetMin, day, slot, at).also { e -> writeItem(e.id, it, r.ml, null, at) }
        }
        val row = WaterEntryEntity(
            r.id,
            clock.nowMillis(),
            at,
            null,
            s.epochMillis,
            s.tzOffsetMin,
            day,
            r.ml,
            code,
            food?.id,
        )
        water.upsert(row)
        return DrinkOutcome.Logged(app.kalil.food.UndoEvent.WaterLogged(r.id, r.ml, code), food?.id)
    }

    /**
     * T414c: the drink as edited — the linked food follows (values = catalog × ml / 100, its moment); a drink that
     * now has no calories drops its food, one that now has them gets one. Null = no such live drink.
     */
    suspend fun edit(
        waterId: String,
        e: DrinkEdit,
        slotAt: suspend (Long) -> MealSlot,
        setDeleted: suspend (String, Boolean) -> Boolean,
        get: suspend (String) -> EntryWithItems?,
    ): app.kalil.food.UndoEvent.DrinkEdited? {
        val before = water.get(waterId)?.takeIf { it.deletedAt == null } ?: return null
        val code = DrinkCatalog.code(e.drink)
        // CR2-01: a meal's plain water has no food of its own (the meal is never touched). CR2-05: neither has a drink
        // whose own item he already removed from its food — the drink is unlinked, the rest of that food stays.
        val foodBefore = ownFoodId(before)?.let { get(it) }
            ?.takeIf { it.entry.deletedAt == null && ownItem(it.items) != null }
        // CR2-01: plain water of a meal stays with its meal while it stays plain water.
        val keepsMeal = isMealWater(before) && code == DrinkCatalog.WATER
        val item = e.catalog.foodItem(code, e.ml.toDouble(), e.name)
        val at = writeClock.stampAll(listOfNotNull(before.updatedAt, foodBefore?.entry?.updatedAt))
        val moved = edited(before, e, code, at)
        var created: String? = null
        val linked = when {
            item == null -> null
            foodBefore != null -> foodBefore.entry.id.also {
                entries.upsert(foodBefore.entry.placedLike(moved).copy(updatedAt = at))
                editOwn(foodBefore, before, e, item, at)
            }
            else -> {
                val slot = slotAt(moved.loggedAt).takeUnless { it == MealSlot.OTHER } ?: MealSlot.SNACK
                val entry = newFood(moved.loggedAt, moved.tzOffsetMin, moved.logicalDay, slot, at)
                writeItem(entry.id, item, e.ml, null, at)
                entry.id.also { created = it }
            }
        }
        water.upsert(moved.copy(foodEntryId = if (keepsMeal) before.foodEntryId else linked))
        // Unlinked first, so the soft delete of the old food doesn't take the drink with it.
        if (item == null && foodBefore != null) dropOwn(foodBefore, at, setDeleted)
        return app.kalil.food.UndoEvent.DrinkEdited(before, foodBefore, created)
    }

    /**
     * CR-01: only the drink's own item follows the edit — a new type recomputes it from the catalog, a new amount
     * rescales it by the ratio (his corrected kcal stay his), a new time leaves it as it is; his other items stay.
     */
    private suspend fun editOwn(
        food: EntryWithItems,
        before: WaterEntryEntity,
        e: DrinkEdit,
        item: app.kalil.core.food.NutritionItem,
        at: Long,
    ) {
        val own = ownItem(food.items)
        when {
            own == null -> writeItem(food.entry.id, item, e.ml, null, at)
            DrinkCatalog.code(e.drink) != before.drink -> items.upsert(own.recomputed(item, e.ml, at))
            e.ml != before.ml -> items.upsert(own.rescaled(before.ml, e.ml, at))
            else -> Unit // the time only: the item is as he left it
        }
    }

    /** CR-01: a drink that now has no calories takes only its own item; a food with nothing else goes whole. */
    private suspend fun dropOwn(food: EntryWithItems, at: Long, setDeleted: suspend (String, Boolean) -> Boolean) {
        val own = ownItem(food.items) ?: return // CR2-05: nothing of the drink is left in it
        if (food.items.none { it.id != own.id }) {
            setDeleted(food.entry.id, true)
            return
        }
        items.upsert(own.copy(deletedAt = at, updatedAt = at))
        entries.upsert(food.entry.copy(updatedAt = at)) // the rest of the meal stays where it was
    }

    /**
     * CR-01: deletes a drinks-diary drink whose food has other items too — the drink and its own item only (one
     * tombstone stamp, so [FoodRepository.restoreDrink] brings back exactly those). False = not that case.
     */
    suspend fun deleteOwn(row: WaterEntryEntity, food: EntryWithItems): Boolean {
        val own = ownItem(food.items)?.takeIf { o -> food.items.any { it.id != o.id } } ?: return false
        val at = writeClock.stampAll(listOf(own.updatedAt, row.updatedAt, food.entry.updatedAt))
        items.upsert(own.copy(deletedAt = at, updatedAt = at))
        water.upsert(row.copy(deletedAt = at, updatedAt = at))
        entries.upsert(food.entry.copy(updatedAt = at))
        return true
    }

    /**
     * CR2-01 / CR2-05: deletes a drink on its own — a meal's plain water (the meal stays), or a drinks-diary drink
     * whose own item he already removed from its food (it is unlinked: that food is his meal now, never deleted with
     * it).
     * False = not one of those.
     */
    suspend fun deleteAlone(row: WaterEntryEntity, food: EntryWithItems?): Boolean {
        val orphan = ownFoodId(row) != null && food != null && ownItem(food.items) == null
        if (!isMealWater(row) && !orphan) return false
        val at = writeClock.stamp(row.updatedAt)
        water.upsert(row.copy(deletedAt = at, updatedAt = at, foodEntryId = row.foodEntryId.takeUnless { orphan }))
        return true
    }

    /**
     * CR2-06: the food of a drink being restored — when it was deleted after the drink (another stamp), it comes back
     * first, so the drink's own part can follow. A meal's plain water comes back on its own (the meal stays as it is).
     */
    suspend fun foodFirst(row: WaterEntryEntity, setDeleted: suspend (String, Boolean) -> Boolean): FoodEntryEntity? {
        val food = row.foodEntryId?.let { entries.get(it) } ?: return null
        val later = food.deletedAt != null && food.deletedAt != row.deletedAt
        if (!later || isMealWater(row)) return food
        setDeleted(food.id, false)
        return entries.get(food.id)
    }

    /** T420b: an item-owned drink's own type, amount and moment (its item was rescaled by the caller). */
    suspend fun retag(waterId: String, e: DrinkEdit) {
        val now = water.get(waterId) ?: return
        val next = edited(now, e, DrinkCatalog.code(e.drink), now.updatedAt)
        if (next != now) water.upsert(next.copy(updatedAt = writeClock.stamp(now.updatedAt)))
    }

    /** [before] with its new drink, amount and (when [DrinkEdit.time] is set) moment on its own day. */
    private suspend fun edited(before: WaterEntryEntity, e: DrinkEdit, code: String, at: Long): WaterEntryEntity {
        val placed = e.time?.let {
            LogicalDay.restamp(java.time.LocalDate.parse(before.logicalDay), it, clock.zone(), clock.dayStartHour())
        } ?: return before.copy(drink = code, ml = e.ml, updatedAt = at)
        return before.copy(
            drink = code,
            ml = e.ml,
            loggedAt = placed.epochMillis,
            tzOffsetMin = placed.offsetMinutes,
            logicalDay = placed.logicalDay.toString(),
            updatedAt = at,
        )
    }

    /** Undo of [edit]: the drink's own values back, the created food gone, the old food as it was. */
    suspend fun undoEdit(
        event: app.kalil.food.UndoEvent.DrinkEdited,
        setDeleted: suspend (String, Boolean) -> Boolean,
        putBack: suspend (EntryWithItems) -> Boolean,
    ): Boolean {
        val now = water.get(event.before.id)?.takeIf { it.deletedAt == null } ?: return false
        val same = now.copy(updatedAt = 0) == event.before.copy(updatedAt = 0)
        if (!same) water.upsert(event.before.copy(updatedAt = writeClock.stamp(now.updatedAt)))
        val removed = event.createdFoodId?.let { id -> entries.get(id)?.deletedAt == null && setDeleted(id, true) }
        val back = event.foodBefore?.let { f ->
            val revived = entries.get(f.entry.id)?.deletedAt != null && setDeleted(f.entry.id, false)
            putBack(f) || revived
        }
        return !same || removed == true || back == true
    }

    /**
     * T420b (G13, item side): a drinks-diary row for each of [entry]'s drink items (`drink` + `ml`), linked to the item
     * (`foodItemId`) and its entry (`foodEntryId`, so it follows the meal's delete, restore and move). Claude's kcal
     * win: no catalog kcal is added. An item with [NewItem.linkWaterId] takes over his hand-logged drink instead
     * ("לקשר?"), whose own drinks-diary food is soft-deleted (no double count).
     */
    suspend fun forItems(
        entry: FoodEntryEntity,
        rows: List<Pair<FoodItemEntity, NewItem>>,
        setDeleted: suspend (String, Boolean) -> Boolean,
    ): ItemDrinks {
        var out = ItemDrinks()
        rows.filter { (row, n) -> n.drink != null && row.ml != null }.forEach { (row, n) ->
            val ml = mlOf(row.ml!!)
            val hand = n.linkWaterId?.let { water.get(it) }
                ?.takeIf { it.deletedAt == null && it.foodItemId == null && !isMealWater(it) }
            val at = writeClock.stamp(hand?.updatedAt ?: Long.MIN_VALUE)
            if (hand != null) {
                water.upsert(hand.copy(foodEntryId = entry.id, foodItemId = row.id, ml = ml, updatedAt = at))
                val food = hand.foodEntryId?.takeIf { entries.get(it)?.deletedAt == null && setDeleted(it, true) }
                out = out.copy(
                    linkedBefore = out.linkedBefore + hand,
                    unlinkedFoodIds = out.unlinkedFoodIds + listOfNotNull(food),
                )
            } else {
                val id = DayClock.newId()
                water.upsert(
                    WaterEntryEntity(
                        id,
                        clock.nowMillis(),
                        at,
                        null,
                        entry.loggedAt,
                        entry.tzOffsetMin,
                        entry.logicalDay,
                        ml,
                        DrinkCatalog.code(n.drink!!),
                        entry.id,
                        row.id,
                    ),
                )
                out = out.copy(created = out.created + id)
            }
        }
        return out
    }

    /**
     * CR-19 / CR2-01: a mixed meal's plain water — a drinks-diary row at the meal's moment with no food item, linked to
     * the meal by `foodEntryId` so it follows the meal's delete, restore, move and copy ([isMealWater]). One he already
     * logged by hand ([NewItem.linkWaterId], "לקשר?") is that row: it is linked to the meal ([PlainWater.linkedBefore]
     * keeps it as it was, for Undo) and nothing is added.
     */
    suspend fun plainWater(entry: FoodEntryEntity, glasses: List<NewItem>): PlainWater {
        val linked = mutableSetOf<String>()
        val before = mutableListOf<WaterEntryEntity>()
        val created = glasses.mapNotNull { n ->
            val hand = n.linkWaterId?.let { water.get(it) }
                ?.takeIf { it.deletedAt == null && it.foodEntryId == null && linked.add(it.id) }
            if (hand != null) {
                before += hand
                water.upsert(hand.copy(foodEntryId = entry.id, updatedAt = writeClock.stamp(hand.updatedAt)))
                return@mapNotNull null
            }
            val id = DayClock.newId()
            val row = WaterEntryEntity(
                id,
                clock.nowMillis(),
                writeClock.stamp(),
                null,
                entry.loggedAt,
                entry.tzOffsetMin,
                entry.logicalDay,
                mlOf(n.ml ?: return@mapNotNull null),
                DrinkCatalog.WATER,
                entry.id,
            )
            water.upsert(row)
            id
        }
        return PlainWater(created, before)
    }

    /**
     * CR2-10: a Claude correction (Replace) that names the meal's water — the meal's plain water becomes the
     * correction's glasses (the old rows are tombstoned, new ones linked); the same amounts change nothing. A
     * correction without water keeps the meal's water (CR-19). [PlainWater.linkedBefore] = the old rows, for Undo.
     */
    suspend fun replacePlainWater(entry: FoodEntryEntity, glasses: List<NewItem>): PlainWater {
        if (glasses.isEmpty()) return PlainWater()
        val current = water.forFoodEntry(entry.id).filter { it.deletedAt == null && isMealWater(it) }
        val wanted = glasses.mapNotNull { n -> n.ml?.let(::mlOf) }
        if (current.map { it.ml }.sorted() == wanted.sorted()) return PlainWater()
        val at = writeClock.stampAll(current.map { it.updatedAt })
        current.forEach { water.upsert(it.copy(deletedAt = at, updatedAt = at)) }
        val added = plainWater(entry, glasses.map { it.copy(linkWaterId = null) })
        return PlainWater(added.created, current)
    }

    /** Undo of [replacePlainWater] / [plainWater]: the new glasses go, the old rows come back as they were. */
    suspend fun undoPlainWater(created: List<String>, before: List<WaterEntryEntity>) {
        created.forEach { setAlone(it, deleted = true) }
        before.forEach { b ->
            val now = water.get(b.id) ?: return@forEach
            water.upsert(b.copy(updatedAt = writeClock.stamp(now.updatedAt)))
        }
    }

    /** Undo of [forItems]'s links, before the meal is deleted: his drinks go back as they were, with their food. */
    suspend fun unlink(
        before: List<WaterEntryEntity>,
        foodIds: List<String>,
        setDeleted: suspend (String, Boolean) -> Boolean,
    ) {
        before.forEach { b ->
            val now = water.get(b.id) ?: return@forEach
            water.upsert(b.copy(updatedAt = writeClock.stamp(now.updatedAt)))
        }
        foodIds.forEach { setDeleted(it, false) }
    }

    /**
     * T420b (G13) after any write of a live [entry] with its [live] items: each item-owned drink lives exactly while
     * its item does (in this entry; at its moment when it just moved here) with the item's ml; a drinks-diary food's
     * drink takes its single item's ml (an amount edited on the food side, T414 follow-up).
     */
    suspend fun sync(entry: FoodEntryEntity, live: List<FoodItemEntity>, at: Long) {
        if (entry.deletedAt != null) return
        val byId = live.associateBy { it.id }
        val ids = byId.keys.toList()
        val rows = (water.forFoodEntry(entry.id) + if (ids.isEmpty()) emptyList() else water.forFoodItems(ids))
            .distinctBy { it.id }
        rows.forEach { w ->
            val next = synced(w, entry, byId, at)
            if (next != w) water.upsert(next.copy(updatedAt = at))
        }
    }

    private fun synced(w: WaterEntryEntity, entry: FoodEntryEntity, byId: Map<String, FoodItemEntity>, at: Long) =
        when (val itemId = w.foodItemId) {
            null -> {
                // CR2-01: a meal's plain water keeps its own amount (it is not the food's drink).
                val ml = ownItem(byId.values)?.ml?.let(::mlOf)?.takeUnless { isMealWater(w) }
                if (ml != null && w.deletedAt == null && w.foodEntryId == entry.id) w.copy(ml = ml) else w
            }
            else -> byId[itemId]?.let { item ->
                val here = w.copy(foodEntryId = entry.id, deletedAt = null, ml = item.ml?.let(::mlOf) ?: w.ml)
                if (w.foodEntryId == entry.id) {
                    here
                } else {
                    here.copy(loggedAt = entry.loggedAt, tzOffsetMin = entry.tzOffsetMin, logicalDay = entry.logicalDay)
                }
            } ?: if (w.foodEntryId == entry.id && w.deletedAt == null) w.copy(deletedAt = at) else w
        }

    /** T420b (T414 follow-up): copies of [source]'s live drinks for its [copy] (item ids mapped old → new). */
    suspend fun copyFor(
        source: String,
        copy: FoodEntryEntity,
        itemIds: Map<String, String>,
        /** 012 T629: some items were copied — only drinks owned by one of them come along. */
        partial: Boolean = false,
    ) {
        val rows = water.forFoodEntry(source).filter {
            it.deletedAt == null && (!partial || it.foodItemId in itemIds.keys)
        }
        if (rows.isEmpty()) return
        val at = writeClock.stamp()
        rows.forEach { w ->
            water.upsert(
                w.copy(
                    id = DayClock.newId(),
                    createdAt = clock.nowMillis(),
                    updatedAt = at,
                    loggedAt = copy.loggedAt,
                    tzOffsetMin = copy.tzOffsetMin,
                    logicalDay = copy.logicalDay,
                    foodEntryId = copy.id,
                    foodItemId = w.foodItemId?.let { itemIds[it] },
                ),
            )
        }
    }

    /** G13 food side: the drinks linked to [entry] follow its new moment (a move to another time or day). */
    suspend fun follow(entry: FoodEntryEntity, at: Long) {
        water.forFoodEntry(entry.id).filter { it.deletedAt == null && !it.sameMoment(entry) }.forEach {
            water.upsert(
                it.copy(
                    loggedAt = entry.loggedAt,
                    tzOffsetMin = entry.tzOffsetMin,
                    logicalDay = entry.logicalDay,
                    updatedAt = at,
                ),
            )
        }
    }

    /** G13: the soft delete / restore of food entry [entryId] takes its drinks along (same tombstone stamp). */
    suspend fun linkedFor(entryId: String, deleted: Boolean, entryDeletedAt: Long?): List<WaterEntryEntity> =
        water.forFoodEntry(entryId).filter { it.deletedAt == if (deleted) null else entryDeletedAt }

    suspend fun setLinked(rows: List<WaterEntryEntity>, deletedAt: Long?, at: Long) =
        rows.forEach { water.upsert(it.copy(deletedAt = deletedAt, updatedAt = at)) }

    /** A drink with no food: its own soft delete / restore (true = changed). */
    suspend fun setAlone(waterId: String, deleted: Boolean): Boolean {
        val row = water.get(waterId) ?: return false
        if ((row.deletedAt != null) == deleted) return false
        val at = writeClock.stamp(row.updatedAt)
        water.upsert(row.copy(deletedAt = if (deleted) at else null, updatedAt = at))
        return true
    }

    suspend fun get(waterId: String): WaterEntryEntity? = water.get(waterId)

    private fun WaterEntryEntity.sameMoment(e: FoodEntryEntity) =
        loggedAt == e.loggedAt && tzOffsetMin == e.tzOffsetMin && logicalDay == e.logicalDay

    private fun FoodEntryEntity.placedLike(w: WaterEntryEntity) =
        copy(loggedAt = w.loggedAt, tzOffsetMin = w.tzOffsetMin, logicalDay = w.logicalDay)

    private suspend fun newFood(loggedAt: Long, offset: Int, day: String, slot: MealSlot, at: Long): FoodEntryEntity {
        val entry = FoodEntryEntity(
            id = DayClock.newId(),
            createdAt = clock.nowMillis(),
            updatedAt = at,
            loggedAt = loggedAt,
            tzOffsetMin = offset,
            logicalDay = day,
            mealSlot = slot,
            source = FoodSource.MANUAL,
        )
        entries.upsert(entry)
        return entry
    }

    private suspend fun writeItem(
        entryId: String,
        n: app.kalil.core.food.NutritionItem,
        ml: Int,
        id: String?,
        at: Long,
    ) = items.upsert(
        FoodItemEntity(
            id = id ?: DayClock.newId(),
            createdAt = clock.nowMillis(),
            updatedAt = at,
            entryId = entryId,
            name = n.name,
            kcal = n.kcal,
            proteinG = n.proteinG,
            carbsG = n.carbsG,
            fatG = n.fatG,
            origin = ItemOrigin.MANUAL,
            qty = ml.toDouble(),
            unit = UNIT_ML,
            ml = ml.toDouble(),
        ),
    )

    /** CR-01: a drink's values with a new type (catalog × ml); its id and when it was added stay. */
    private fun FoodItemEntity.recomputed(n: app.kalil.core.food.NutritionItem, ml: Int, at: Long) = copy(
        name = n.name,
        kcal = n.kcal,
        proteinG = n.proteinG,
        carbsG = n.carbsG,
        fatG = n.fatG,
        qty = ml.toDouble(),
        unit = UNIT_ML,
        ml = ml.toDouble(),
        updatedAt = at,
    )

    companion object {
        const val UNIT_ML = "ml"

        /**
         * CR2-01: a meal's plain water (CR-19) — a row of code `water` linked to a meal by its entry only (no item of
         * its own). It follows its meal (delete, restore, move, copy) but is never the meal's "own drink": plain water
         * is pinned at 0 kcal (G12, [app.kalil.core.food.DrinkCatalog]), so the drinks diary never gives it a food,
         * and a row like this can only come from a meal.
         */
        fun isMealWater(w: WaterEntryEntity): Boolean =
            w.foodItemId == null && w.foodEntryId != null && DrinkCatalog.code(w.drink) == DrinkCatalog.WATER

        /**
         * G13 / CR-09 / CR2-01: the food a drinks-diary drink stands for (its latte's own food) — a row with no item of
         * its own that is not a meal's plain water; null otherwise.
         */
        fun ownFoodId(w: WaterEntryEntity): String? = w.foodEntryId?.takeIf { w.foodItemId == null && !isMealWater(w) }

        /** CR-19: a Claude item that is plain water (code `water`, 0 kcal, with a volume) — a drinks-diary row only. */
        fun isPlainWater(n: NewItem): Boolean =
            n.drink != null && n.ml != null && n.kcal == 0.0 && DrinkCatalog.code(n.drink) == DrinkCatalog.WATER

        /**
         * CR-01: the item a drinks-diary drink (a water row with no `foodItemId`) stands for in its food — the oldest
         * item with a volume; null = none (he removed it in the edit sheet).
         */
        fun ownItem(items: Collection<FoodItemEntity>): FoodItemEntity? =
            items.filter { it.ml != null }.minWithOrNull(compareBy({ it.createdAt }, { it.id }))

        /** CR-01 / T420b: [this] at a new volume — the same ratio for every value (his corrected kcal stay his). */
        fun FoodItemEntity.rescaled(fromMl: Int, toMl: Int, at: Long): FoodItemEntity {
            val p = app.kalil.core.food.PortionMath.multiply(
                app.kalil.core.food.Portion(grams, qty, kcal, proteinG, carbsG, fatG),
                toMl.toDouble() / fromMl,
            )
            return copy(
                grams = p.grams,
                qty = if (unit == UNIT_ML) toMl.toDouble() else p.qty,
                kcal = p.kcal,
                proteinG = p.proteinG,
                carbsG = p.carbsG,
                fatG = p.fatG,
                ml = toMl.toDouble(),
                updatedAt = at,
            )
        }

        /**
         * CR-09 / CR2-02: a drinks-diary food that is only its drink — one item, the one with a volume. A sandwich he
         * added makes it a meal (it then marks its meal logged, on Today and for reminders).
         */
        fun drinkOnly(items: Collection<FoodItemEntity>): Boolean = items.size == 1 && ownItem(items) != null

        /** A drink row's whole ml, inside the diary's range. */
        fun mlOf(ml: Double): Int = Math.round(ml).toInt().coerceIn(1, WaterRepository.MAX_ML_PER_ENTRY)
    }
}
