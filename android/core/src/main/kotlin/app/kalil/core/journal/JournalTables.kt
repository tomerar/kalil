package app.kalil.core.journal

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The journaled tables and how each is reverted (data-model §3, A-2, A-24). The app's recorder captures exactly
 * these; everything else is settings or derived data.
 */
object JournalTables {
    const val UPDATED_AT = "updatedAt"
    const val DELETED_AT = "deletedAt"
    const val SKIPPED_SLOTS = "skippedSlots"

    const val FOOD_ENTRY = "food_entry"
    const val FOOD_ITEM = "food_item"
    const val LIBRARY_FOOD = "library_food"
    const val WATER_ENTRY = "water_entry"
    const val WEIGHT_ENTRY = "weight_entry"
    const val WORKOUT_LOG = "workout_log"
    const val MICRO_WORKOUT_LOG = "micro_workout_log"
    const val DAY_STATUS = "day_status"
    const val FAST_LOG = "fast_log"
    const val CHECK_IN = "check_in"
    const val MED_DOSE = "med_dose"
    const val MED_SIDE_EFFECT = "med_side_effect"
    const val MED_TASK = "med_task"

    /** 016 A-8 (FR-MA122): the medication rows and the hunger answers are journaled too. */
    const val MEDICATION = "medication"
    const val MED_HUNGER = "med_hunger"
    const val MEAL_WINDOW = "meal_window"

    /** Every table a change group may touch (the recorder's list); `meal_window` only in a meal-move answer (A-24). */
    val ALL = listOf(
        FOOD_ENTRY,
        FOOD_ITEM,
        LIBRARY_FOOD,
        WATER_ENTRY,
        WEIGHT_ENTRY,
        WORKOUT_LOG,
        MICRO_WORKOUT_LOG,
        DAY_STATUS,
        FAST_LOG,
        CHECK_IN,
        MED_DOSE,
        MED_SIDE_EFFECT,
        MED_TASK,
        MEAL_WINDOW,
        MEDICATION,
        MED_HUNGER,
    )

    val MED = setOf(MED_DOSE, MED_SIDE_EFFECT, MED_TASK, MEDICATION, MED_HUNGER)

    /**
     * A revert never brings a row back to life while another live row holds its key (011 review R4, R9): a weigh-in
     * per logical day (P0-08), and a Claude answer's fingerprint (A-20: a redo of an undone import refuses once the
     * same answer was logged again). A null key never clashes.
     */
    val ONE_LIVE_PER = mapOf(WEIGHT_ENTRY to "logicalDay", FOOD_ENTRY to "claudeFingerprint")

    /** Compared and reverted per changed field (shared by every log of the day, J-2). */
    val FIELD_WISE = setOf(DAY_STATUS)

    /** DELTA counters: reverted as an inverse, clamped at 0. */
    val COUNTERS = setOf("useCount")

    /** A library food's use (F1-15): a log changes these; later uses are kept on a revert, never compared. */
    val USE_FIELDS = setOf("useCount", "lastUsedAt", "lastQty", "lastGrams")

    /** Bookkeeping columns: a change of only these is a TOUCH (A-2). */
    val BOOKKEEPING = setOf(UPDATED_AT, "importedAt", "claudeRef")

    /** fast_log is derived from the food (D-54): recomputed after every revert, never reverted itself. */
    private val DERIVED = setOf(FAST_LOG)

    /** A field-wise row that didn't exist = no state. */
    fun fieldWiseDefaults(table: String): JsonObject = when (table) {
        DAY_STATUS -> JsonObject(
            mapOf(
                "markedComplete" to JsonPrimitive(false),
                "state" to JsonNull,
                SKIPPED_SLOTS to JsonPrimitive(""),
                DELETED_AT to JsonNull,
            ),
        )
        else -> JsonObject(emptyMap())
    }

    fun roleOf(table: String, before: JsonObject?, after: JsonObject?): Role = when {
        table in DERIVED -> Role.TOUCH
        table == LIBRARY_FOOD -> Role.DELTA
        before != null &&
            after != null &&
            (before.keys + after.keys).all {
                it in BOOKKEEPING || (before[it] ?: JsonNull) == (after[it] ?: JsonNull)
            } ->
            Role.TOUCH
        else -> Role.ROW
    }
}
