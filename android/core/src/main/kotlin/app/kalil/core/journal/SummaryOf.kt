package app.kalil.core.journal

import app.kalil.core.food.roundKcal
import app.kalil.core.model.MealSlot
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.roundToInt

/**
 * The summary of a group, derived from the rows it touched (data-model §2 examples). Deriving it from the rows means
 * no write path can journal a wrong or missing sentence (R61); a caller only adds what rows can't say (a medication's
 * name, D-80; [hint] for a drink logged with its linked food).
 */
object SummaryOf {
    fun rows(rows: List<RowChange>, hint: Area? = null, names: List<String> = emptyList()): ChangeSummary {
        // A group of only library rows (My foods) is named after them (T603).
        val primary = rows.filter { it.role == Role.ROW }.ifEmpty { rows.filter { it.role == Role.DELTA } }
        val area = hint ?: areaOf(primary)
        val base = when (area) {
            Area.FOOD -> food(primary, rows)
            Area.WATER -> water(primary)
            Area.WEIGHT -> weight(primary)
            Area.MOVEMENT -> movement(primary)
            Area.DAY -> mealMove(primary) ?: day(primary)
            Area.MED -> med(primary)
        }
        return if (names.isEmpty()) base else base.copy(names = ChangeSummary.of(area, base.kind, names).names)
    }

    /** A revert's summary: the reverted group's data, kind REVERT, [ChangeSummary.revertsKind] = what was reverted. */
    fun revertOf(original: ChangeSummary?): ChangeSummary = (
        original
            ?: ChangeSummary(area = Area.FOOD, kind = Kind.EDIT)
    )
        .copy(kind = Kind.REVERT, revertsKind = original?.kind)

    private fun areaOf(rows: List<RowChange>): Area {
        val tables = rows.map { it.table }.toSet()
        val water = rows.filter { it.table == JournalTables.WATER_ENTRY }
        val linkedFood = water.mapNotNull { (it.after ?: it.before)?.str("foodEntryId") }.toSet()
        val entries = rows.filter { it.table == JournalTables.FOOD_ENTRY }.map { it.rowId }.toSet()
        return when {
            water.isNotEmpty() && entries.all { it in linkedFood } -> Area.WATER
            JournalTables.FOOD_ENTRY in tables || JournalTables.FOOD_ITEM in tables -> Area.FOOD
            JournalTables.WATER_ENTRY in tables -> Area.WATER
            JournalTables.WEIGHT_ENTRY in tables -> Area.WEIGHT
            JournalTables.WORKOUT_LOG in tables || JournalTables.MICRO_WORKOUT_LOG in tables -> Area.MOVEMENT
            tables.any { it in JournalTables.MED } -> Area.MED
            JournalTables.LIBRARY_FOOD in tables -> Area.FOOD
            else -> Area.DAY
        }
    }

    /**
     * The first medication table touched — but a dose wins (review R-7: a mark that also moves the start day back
     * writes the medication row first, and its line is still „נרשם …“).
     */
    private fun medPart(rows: List<RowChange>): MedPart? = when (
        rows.map { it.table }.let { t ->
            JournalTables.MED_DOSE.takeIf { it in t } ?: t.firstOrNull(JournalTables.MED::contains)
        }
    ) {
        JournalTables.MED_DOSE -> MedPart.DOSE
        JournalTables.MED_SIDE_EFFECT -> MedPart.SIDE_EFFECT
        JournalTables.MED_TASK -> MedPart.TASK
        JournalTables.MED_HUNGER -> MedPart.HUNGER
        JournalTables.MEDICATION -> if (rows.filter { it.table == JournalTables.MEDICATION }.all { it.supplyOnly() }) {
            MedPart.SUPPLY
        } else {
            MedPart.MEDICATION
        }
        else -> null
    }

    /** 016 A-8: the MED summary — the part, and for a dose / hunger / supply change the facts its bar line shows. */
    private fun med(rows: List<RowChange>): ChangeSummary {
        val part = medPart(rows)
        val base = ChangeSummary(area = Area.MED, kind = kindOf(rows), day = rows.dayOf(), medPart = part)
        val first = part?.let { p -> rows.firstOrNull { it.table == tableOf(p) } }
        val after = first?.after
        return when (part) {
            MedPart.DOSE -> if (rows.count { it.table == JournalTables.MED_DOSE } == 1) {
                base.copy(medStatus = after?.str("status"), takenAt = after?.lng("takenAt"), site = after?.str("site"))
            } else {
                base.copy(count = rows.count { it.table == JournalTables.MED_DOSE })
            }
            MedPart.HUNGER -> base.copy(medValue = after?.lng("value")?.toInt())
            MedPart.SUPPLY -> {
                val now = after?.lng("supplyCount")?.toInt()
                val was = first?.before?.lng("supplyCount")?.toInt()
                base.copy(medNow = now, medValue = if (now != null && was != null) now - was else null)
            }
            else -> base
        }
    }

    private fun tableOf(part: MedPart) = when (part) {
        MedPart.DOSE -> JournalTables.MED_DOSE
        MedPart.SIDE_EFFECT -> JournalTables.MED_SIDE_EFFECT
        MedPart.TASK -> JournalTables.MED_TASK
        MedPart.HUNGER -> JournalTables.MED_HUNGER
        MedPart.MEDICATION, MedPart.SUPPLY -> JournalTables.MEDICATION
    }

    private val SUPPLY_FIELDS = setOf("supplyCount", "supplySetAt", "supplyPerPack")

    /** A medication row whose change is only its supply count (FR-MA64): the bar says „נוספו … · עכשיו …“. */
    private fun RowChange.supplyOnly(): Boolean {
        val b = before ?: return false
        val a = after ?: return false
        val changed = (b.keys + a.keys).filter { (b[it] ?: JsonNull) != (a[it] ?: JsonNull) }
        return changed.isNotEmpty() && changed.all { it in SUPPLY_FIELDS || it in JournalTables.BOOKKEEPING }
    }

    private fun JsonObject.lng(field: String): Long? = (this[field] as? JsonPrimitive)?.takeIf {
        it !is JsonNull
    }?.content?.toDoubleOrNull()?.toLong()

    private fun kindOf(rows: List<RowChange>): Kind {
        if (rows.isEmpty()) return Kind.EDIT
        return when {
            rows.all { it.before == null || (it.before.deleted() && !it.after.deleted()) } -> Kind.ADD
            rows.all { !it.before.deleted() && it.after.deleted() } -> Kind.DELETE
            else -> Kind.EDIT
        }
    }

    private fun food(rows: List<RowChange>, all: List<RowChange> = rows): ChangeSummary {
        val entries = rows.filter { it.table == JournalTables.FOOD_ENTRY }
        val items = rows.filter { it.table == JournalTables.FOOD_ITEM }
        val kind = foodKind(rows, entries, items)
        val deleted = kind == Kind.DELETE
        // BUG-076: a meal moved from ⋮ or selection only touches its items (their `updatedAt`) — still what moved.
        val moved = all.filter { it.table == JournalTables.FOOD_ITEM && it.role == Role.TOUCH }
            .takeIf { kind == Kind.MOVE && items.isEmpty() }
            .orEmpty()
        val shown = items.ifEmpty { moved }.filter { (if (deleted) it.before else it.after) != null }
        // A My foods change alone (no meal): the food's own name.
        val named = shown.ifEmpty { rows.filter { it.table == JournalTables.LIBRARY_FOOD } }
        val names = named.mapNotNull { (if (deleted) it.before else it.after)?.str("name") }
        val entryBefore = entries.firstOrNull()?.before
        val entryAfter = entries.firstOrNull()?.after
        val created = kind == Kind.ADD || kind == Kind.COPY
        val placed = kind == Kind.MOVE || kind == Kind.COPY
        return ChangeSummary(
            area = Area.FOOD,
            kind = kind,
            names = ChangeSummary.of(Area.FOOD, kind, names).names,
            count = shown.size.coerceAtLeast(1),
            kcal = kcal(shown, after = !deleted),
            kcalBefore = kcal(items.filter { it.before != null }, after = false).takeIf { kind == Kind.EDIT },
            slot = slotOf(if (created) entryAfter else entryBefore ?: entryAfter),
            toSlot = slotOf(entryAfter).takeIf { kind == Kind.MOVE },
            day = (entryBefore ?: entryAfter)?.str("logicalDay") ?: rows.dayOf(),
            toDay = entryAfter?.str("logicalDay")?.takeIf { placed },
        )
    }

    private fun foodKind(rows: List<RowChange>, entries: List<RowChange>, items: List<RowChange>): Kind = when {
        entries.any { it.placeChanged() } || items.any { it.changed("entryId") } -> Kind.MOVE
        entries.any { it.before == null && it.after?.str("copiedFromId") != null } -> Kind.COPY
        else -> kindOf(rows)
    }

    /** A live entry moved to another meal or day. */
    private fun RowChange.placeChanged(): Boolean =
        before != null &&
            !before.deleted() &&
            after != null &&
            !after.deleted() &&
            (changed("mealSlot") || changed("logicalDay"))

    private fun RowChange.changed(field: String): Boolean =
        before != null && after != null && before.str(field) != after.str(field)

    private fun water(rows: List<RowChange>): ChangeSummary {
        val drinks = rows.filter { it.table == JournalTables.WATER_ENTRY }
        val kind = kindOf(drinks)
        val shown = drinks.map { if (kind == Kind.DELETE) it.before else it.after ?: it.before }
        return ChangeSummary(
            area = Area.WATER,
            kind = kind,
            names = shown.mapNotNull { it?.str("drink") }.distinct().take(ChangeSummary.MAX_NAMES),
            count = drinks.size.coerceAtLeast(1),
            ml = shown.sumOf { it?.num("ml") ?: 0.0 }.roundToInt(),
            day = drinks.dayOf(),
        )
    }

    private fun weight(rows: List<RowChange>): ChangeSummary {
        val w = rows.filter { it.table == JournalTables.WEIGHT_ENTRY }
        val kind = kindOf(w)
        return ChangeSummary(
            area = Area.WEIGHT,
            kind = kind,
            count = w.size.coerceAtLeast(1),
            kg = w.firstOrNull()?.let { (if (kind == Kind.DELETE) it.before else it.after)?.num("kg") },
            day = w.dayOf(),
        )
    }

    private fun movement(rows: List<RowChange>): ChangeSummary {
        val m = rows.filter { it.table == JournalTables.WORKOUT_LOG || it.table == JournalTables.MICRO_WORKOUT_LOG }
        val kind = kindOf(m)
        val shown = m.mapNotNull { if (kind == Kind.DELETE) it.before else it.after }
        val minutes = shown.sumOf { it.num("durationMin") ?: 0.0 }.roundToInt()
        return ChangeSummary(
            area = Area.MOVEMENT,
            kind = kind,
            names = shown.mapNotNull { it.str("type") }.distinct().take(ChangeSummary.MAX_NAMES),
            count = m.size.coerceAtLeast(1),
            minutes = minutes.takeIf { it > 0 },
            day = m.dayOf(),
        )
    }

    /** A-24: the meal-move answer — the meal's time changed (an edit of that meal, not a day state). */
    private fun mealMove(rows: List<RowChange>): ChangeSummary? = rows.firstOrNull {
        it.table == JournalTables.MEAL_WINDOW
    }?.let { w ->
        ChangeSummary(area = Area.DAY, kind = Kind.EDIT, slot = slotOf(w.after ?: w.before), day = rows.dayOf())
    }

    private fun day(rows: List<RowChange>): ChangeSummary {
        val status = rows.firstOrNull { it.table == JournalTables.DAY_STATUS }
        val action: DayAction
        var slot: MealSlot? = null
        if (status != null) {
            val before = status.before ?: JournalTables.fieldWiseDefaults(JournalTables.DAY_STATUS)
            val after = status.after ?: before
            val was = app.kalil.core.day.SkippedSlots.decode(before.str(JournalTables.SKIPPED_SLOTS).orEmpty())
            val became = app.kalil.core.day.SkippedSlots.decode(after.str(JournalTables.SKIPPED_SLOTS).orEmpty())
            action = when {
                before.str("state") == null && after.str("state") != null -> DayAction.CLOSE
                before.str("state") != null && after.str("state") == null -> DayAction.REOPEN
                (became - was).isNotEmpty() -> DayAction.SKIP_MEAL.also {
                    slot =
                        (became - was).minByOrNull { it.ordinal }
                }
                (was - became).isNotEmpty() -> DayAction.UNSKIP_MEAL.also {
                    slot =
                        (was - became).minByOrNull { it.ordinal }
                }
                else -> DayAction.CLOSE
            }
        } else if (rows.any { it.table == JournalTables.CHECK_IN }) {
            action = DayAction.CHECK_IN
        } else {
            action = DayAction.FAST
        }
        return ChangeSummary(area = Area.DAY, kind = Kind.DAY, dayAction = action, slot = slot, day = rows.dayOf())
    }

    private fun kcal(rows: List<RowChange>, after: Boolean): Int? = rows
        .mapNotNull { (if (after) it.after else it.before)?.num("kcal") }
        .takeIf { it.isNotEmpty() }
        ?.sum()?.roundKcal() // RR3 (BUG-102): a damaged row's NaN never fails the write it summarizes

    private fun slotOf(row: JsonObject?): MealSlot? = row?.str("mealSlot")?.let { s ->
        MealSlot.entries.firstOrNull {
            it.name ==
                s
        }
    }

    private fun List<RowChange>.dayOf(): String? = firstNotNullOfOrNull { (it.after ?: it.before)?.str("logicalDay") }

    private fun JsonObject?.deleted(): Boolean =
        this != null && this[JournalTables.DELETED_AT].let { it != null && it != JsonNull }

    private fun JsonObject.str(field: String): String? = (this[field] as? JsonPrimitive)?.takeIf {
        it !is JsonNull
    }?.content

    private fun JsonObject.num(field: String): Double? = (this[field] as? JsonPrimitive)?.takeIf {
        it !is JsonNull
    }?.doubleOrNull
}
