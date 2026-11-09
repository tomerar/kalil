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
        val foodBefore = before.foodEntryId?.let { get(it) }?.takeIf { it.entry.deletedAt == null }
        val item = e.catalog.foodItem(code, e.ml.toDouble(), e.name)
        val at = writeClock.stampAll(listOfNotNull(before.updatedAt, foodBefore?.entry?.updatedAt))
        val moved = edited(before, e, code, at)
        var created: String? = null
        val linked = when {
            item == null -> null
            foodBefore != null -> foodBefore.entry.id.also { id ->
                entries.upsert(foodBefore.entry.placedLike(moved).copy(updatedAt = at))
                foodBefore.items.forEach { items.upsert(it.copy(deletedAt = at, updatedAt = at)) }
                writeItem(id, item, e.ml, foodBefore.items.firstOrNull()?.id, at)
            }
            else -> {
                val slot = slotAt(moved.loggedAt).takeUnless { it == MealSlot.OTHER } ?: MealSlot.SNACK
                val entry = newFood(moved.loggedAt, moved.tzOffsetMin, moved.logicalDay, slot, at)
                writeItem(entry.id, item, e.ml, null, at)
                entry.id.also { created = it }
            }
        }
        water.upsert(moved.copy(foodEntryId = linked))
        // Unlinked first, so the soft delete of the old food doesn't take the drink with it.
        if (item == null && foodBefore != null) setDeleted(foodBefore.entry.id, true)
        return app.kalil.food.UndoEvent.DrinkEdited(before, foodBefore, created)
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

    companion object {
        const val UNIT_ML = "ml"
    }
}
