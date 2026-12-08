package app.kalil.data.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import app.kalil.core.day.DayState
import app.kalil.data.entity.CheckInEntity
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.entity.CoachNoteEntity
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.entity.MicroExerciseEntity
import app.kalil.data.entity.MicroWorkoutLogEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.ReminderConfigEntity
import app.kalil.data.entity.StepDayEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.data.entity.WeeklySummaryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.data.entity.WorkoutPlanEntity
import kotlinx.coroutines.flow.Flow

/**
 * B14 (SM-F-19): an entry and its items read in ONE query (@Embedded + @Relation in one @Transaction), so Today never
 * sees an entry without its items (a momentary 0-kcal meal). The relation loads tombstoned items too; the repository
 * filters them (`deletedAt != null` → hidden).
 */
data class EntryWithItemsRow(
    @Embedded val entry: FoodEntryEntity,
    @Relation(parentColumn = "id", entityColumn = "entryId") val items: List<FoodItemEntity>,
)

/** A counted entry's time and kcal (live items only), for the fast recompute (T439, G15). */
data class EntryKcal(val loggedAt: Long, val kcal: Double)

/** 008 FR-E30: one entry for the rough-size history. */
data class SizeRow(
    val logicalDay: String,
    val mealSlot: app.kalil.core.model.MealSlot,
    val source: app.kalil.core.model.FoodSource,
    val aiStatus: app.kalil.core.model.AiStatus,
    val kcal: Double,
)

/** 008 FR-E60: one live entry's logical day and time. */
data class DayTime(val logicalDay: String, val loggedAt: Long)

/** 014 T670: one day's confirmed macro grams; [missing] = items with kcal and no macros (A-32). */
data class DayMacrosRow(
    val logicalDay: String,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val missing: Int,
)

/**
 * T416: one logical day's totals for History — counted kcal and meals (manual or confirmed, the adaptive target's
 * inputs), every live entry, and whether he marked the day complete.
 */
data class DayTotalsRow(
    val logicalDay: String,
    val kcal: Double,
    val meals: Int,
    val entries: Int,
    val markedComplete: Boolean,
    /** 008 (schema 4): the day's stored state name, its skipped slots and its photos waiting for details. */
    val state: String? = null,
    val skippedSlots: String = "",
    val pending: Int = 0,
    /** 008 FR-E60: the earliest live entry's time (null on a day with no entry). */
    val firstAt: Long? = null,
)

// Every DAO exposes `all()` (including tombstones, for backup) and `clear()` (Replace restore,
// inside a transaction). UI reads always filter `deletedAt IS NULL`.

@Dao
interface ProfileDao : BaseDao<ProfileEntity> {
    @Query("SELECT * FROM profile WHERE id = 'profile' AND deletedAt IS NULL")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 'profile' AND deletedAt IS NULL")
    suspend fun get(): ProfileEntity?

    @Query("SELECT * FROM profile")
    suspend fun all(): List<ProfileEntity>

    @Query("DELETE FROM profile")
    suspend fun clear()
}

@Dao
interface FastingConfigDao : BaseDao<FastingConfigEntity> {
    @Query("SELECT * FROM fasting_config WHERE deletedAt IS NULL LIMIT 1")
    fun observe(): Flow<FastingConfigEntity?>

    @Query("SELECT * FROM fasting_config")
    suspend fun all(): List<FastingConfigEntity>

    @Query("DELETE FROM fasting_config")
    suspend fun clear()
}

@Dao
interface FoodEntryDao : BaseDao<FoodEntryEntity> {
    @Transaction
    @Query("SELECT * FROM food_entry WHERE logicalDay = :day AND deletedAt IS NULL ORDER BY loggedAt")
    fun observeDayWithItems(day: String): Flow<List<EntryWithItemsRow>>

    @Transaction
    @Query("SELECT * FROM food_entry WHERE id = :id")
    fun observeWithItems(id: String): Flow<EntryWithItemsRow?>

    @Query("SELECT * FROM food_entry WHERE id = :id")
    suspend fun get(id: String): FoodEntryEntity?

    /**
     * G9: a live entry imported from this Claude block within the window (non-unique index on the column). T555 R4:
     * the window runs from the import (`importedAt`), so a photo snapped days ago and completed by a round counts.
     */
    @Query(
        "SELECT * FROM food_entry WHERE claudeFingerprint = :fingerprint AND deletedAt IS NULL " +
            "AND COALESCE(importedAt, createdAt) > :since ORDER BY COALESCE(importedAt, createdAt) DESC LIMIT 1",
    )
    suspend fun liveByFingerprint(fingerprint: String, since: Long): FoodEntryEntity?

    /** T420b (G10): entries imported with Claude's [ref] since [since] (from the import, T555 R4), newest first. */
    @Query(
        "SELECT * FROM food_entry WHERE claudeRef = :ref AND COALESCE(importedAt, createdAt) > :since " +
            "ORDER BY COALESCE(importedAt, createdAt) DESC",
    )
    suspend fun byClaudeRef(ref: String, since: Long): List<FoodEntryEntity>

    /** 008 FR-E28 (A-3): live pending photos (PENDING/FAILED with a photo) that a round gave a ref — no time window. */
    @Query(
        "SELECT * FROM food_entry WHERE claudeRef IS NOT NULL AND deletedAt IS NULL " +
            "AND aiStatus IN " + DayState.PHOTO_WAITING_SQL + " AND photoPath IS NOT NULL",
    )
    suspend fun pendingWithRef(): List<FoodEntryEntity>

    /** Counted entries (manual or confirmed) since [since], with the kcal of their live items. */
    @Query(
        "SELECT e.loggedAt AS loggedAt, COALESCE(SUM(i.kcal), 0) AS kcal FROM food_entry e " +
            "LEFT JOIN food_item i ON i.entryId = e.id AND i.deletedAt IS NULL " +
            "WHERE e.deletedAt IS NULL AND e.aiStatus IN ('NONE', 'CONFIRMED') AND e.loggedAt >= :since " +
            "GROUP BY e.id",
    )
    suspend fun kcalSince(since: Long): List<EntryKcal>

    /**
     * 008 FR-E30: per live entry in [from, to) (logical days), its slot, source, status and live-item kcal — the
     * rough-size history.
     */
    @Query(
        "SELECT e.logicalDay AS logicalDay, e.mealSlot AS mealSlot, e.source AS source, e.aiStatus AS aiStatus, " +
            "COALESCE(SUM(i.kcal), 0) AS kcal FROM food_entry e " +
            "LEFT JOIN food_item i ON i.entryId = e.id AND i.deletedAt IS NULL " +
            "WHERE e.deletedAt IS NULL AND e.logicalDay >= :from AND e.logicalDay < :to GROUP BY e.id",
    )
    suspend fun sizeRows(from: String, to: String): List<SizeRow>

    /** 008 NC-3 (a): days in [from, to) with a live SNACK entry. */
    @Query(
        "SELECT COUNT(DISTINCT logicalDay) FROM food_entry WHERE deletedAt IS NULL AND mealSlot = 'SNACK' " +
            "AND logicalDay >= :from AND logicalDay < :to",
    )
    suspend fun snackDays(from: String, to: String): Int

    /** 008 A-1: when each live photo still waiting for details was eaten — food for a fast, kcal unknown. */
    @Query(
        "SELECT loggedAt FROM food_entry WHERE deletedAt IS NULL AND photoPath IS NOT NULL " +
            "AND aiStatus IN " + DayState.PHOTO_WAITING_SQL + " AND loggedAt >= :since",
    )
    suspend fun waitingPhotoTimesSince(since: Long): List<Long>

    /** 008 R9: any live entry before [day] (a long lapse is not a fresh install). */
    @Query("SELECT EXISTS(SELECT 1 FROM food_entry WHERE deletedAt IS NULL AND logicalDay < :day)")
    suspend fun anyLiveBefore(day: String): Boolean

    /** When every entry since [since] was eaten, deleted ones included (a fast broken by food ends at one of them). */
    @Query("SELECT loggedAt FROM food_entry WHERE loggedAt >= :since")
    suspend fun loggedTimesSince(since: Long): List<Long>

    @Query("SELECT * FROM food_entry WHERE aiStatus = 'PENDING' AND deletedAt IS NULL ORDER BY loggedAt")
    suspend fun pending(): List<FoodEntryEntity>

    /** 008 FR-E23: photo paths of live entries still waiting for details — retention never deletes them. */
    @Query(
        "SELECT photoPath FROM food_entry WHERE deletedAt IS NULL AND photoPath IS NOT NULL " +
            "AND aiStatus IN " + DayState.PHOTO_WAITING_SQL,
    )
    suspend fun waitingPhotos(): List<String>

    /** CR-15: the live entries of [days] (a reminder reads today and yesterday, never every row). */
    @Query("SELECT * FROM food_entry WHERE logicalDay IN (:days) AND deletedAt IS NULL ORDER BY loggedAt")
    suspend fun liveOnDays(days: List<String>): List<FoodEntryEntity>

    /** CR-15: live entries eaten since [since] (the meal reminder's favorite, last 14 days). */
    @Query("SELECT * FROM food_entry WHERE deletedAt IS NULL AND loggedAt >= :since")
    suspend fun liveLoggedSince(since: Long): List<FoodEntryEntity>

    /** DR-04: tombstones since [since] (Recently deleted), newest first. */
    @Query("SELECT * FROM food_entry WHERE deletedAt IS NOT NULL AND deletedAt >= :since ORDER BY deletedAt DESC")
    suspend fun deletedSince(since: Long): List<FoodEntryEntity>

    /**
     * T416 (L9): every day's totals since [since] in ONE query (no per-day reads): live entries with their live items
     * grouped by day, plus every live `day_status` row with a state, a skip or the 1.6 mark (008: their state,
     * skips and the count of photos waiting for details come along). Observed: any food or day-status write refreshes
     * History.
     */
    @Query(
        "SELECT logicalDay, SUM(kcal) AS kcal, SUM(meals) AS meals, SUM(entries) AS entries, " +
            "MAX(marked) AS markedComplete, MAX(state) AS state, COALESCE(MAX(skipped), '') AS skippedSlots, " +
            "SUM(pending) AS pending, MIN(firstAt) AS firstAt FROM (" +
            "SELECT e.logicalDay AS logicalDay, " +
            "COALESCE(SUM(CASE WHEN e.aiStatus IN ('NONE', 'CONFIRMED') THEN i.kcal END), 0) AS kcal, " +
            "COUNT(DISTINCT CASE WHEN e.aiStatus IN ('NONE', 'CONFIRMED') THEN e.id END) AS meals, " +
            "COUNT(DISTINCT e.id) AS entries, 0 AS marked, NULL AS state, NULL AS skipped, " +
            "COUNT(DISTINCT CASE WHEN e.aiStatus IN " + DayState.PHOTO_WAITING_SQL + " " +
            "AND e.photoPath IS NOT NULL THEN e.id END) AS pending, MIN(e.loggedAt) AS firstAt " +
            "FROM food_entry e LEFT JOIN food_item i ON i.entryId = e.id AND i.deletedAt IS NULL " +
            "WHERE e.deletedAt IS NULL AND e.logicalDay >= :since GROUP BY e.logicalDay " +
            "UNION ALL SELECT logicalDay, 0, 0, 0, markedComplete, state, skippedSlots, 0, NULL FROM day_status " +
            "WHERE deletedAt IS NULL AND logicalDay >= :since " +
            "AND (markedComplete = 1 OR state IS NOT NULL OR skippedSlots != '')" +
            ") GROUP BY logicalDay ORDER BY logicalDay DESC",
    )
    fun observeDayTotals(since: String): Flow<List<DayTotalsRow>>

    /**
     * 014 T670 (FR-G07, A-32): each day's confirmed macro grams since [since] — protein for the protein chart, all
     * three for the Calories full view's split; `missing` = items with kcal but no protein, carbs or fat. Read only.
     */
    @Query(
        "SELECT e.logicalDay AS logicalDay, COALESCE(SUM(i.proteinG), 0) AS proteinG, " +
            "COALESCE(SUM(i.carbsG), 0) AS carbsG, COALESCE(SUM(i.fatG), 0) AS fatG, " +
            "COUNT(CASE WHEN i.kcal > 0 AND i.proteinG + i.carbsG + i.fatG = 0 THEN 1 END) AS missing " +
            "FROM food_entry e JOIN food_item i ON i.entryId = e.id AND i.deletedAt IS NULL " +
            "WHERE e.deletedAt IS NULL AND e.aiStatus IN ('NONE', 'CONFIRMED') AND e.logicalDay >= :since " +
            "GROUP BY e.logicalDay",
    )
    fun observeDayMacros(since: String): Flow<List<DayMacrosRow>>

    /** 008 FR-E60: when each live entry since [since] (any aiStatus) was eaten — `LoggedDay` reads them. */
    @Query("SELECT logicalDay, loggedAt FROM food_entry WHERE deletedAt IS NULL AND logicalDay >= :since")
    fun observeEntryTimes(since: String): Flow<List<DayTime>>

    @Query("SELECT * FROM food_entry")
    suspend fun all(): List<FoodEntryEntity>

    @Query("DELETE FROM food_entry")
    suspend fun clear()
}

@Dao
interface FoodItemDao : BaseDao<FoodItemEntity> {
    @Query("SELECT * FROM food_item WHERE entryId = :entryId AND deletedAt IS NULL")
    suspend fun forEntry(entryId: String): List<FoodItemEntity>

    /** DR-04: every item of an entry, tombstones included. */
    @Query("SELECT * FROM food_item WHERE entryId = :entryId")
    suspend fun allForEntry(entryId: String): List<FoodItemEntity>

    @Query("SELECT * FROM food_item")
    suspend fun all(): List<FoodItemEntity>

    /** T407: the unit of the newest live item logged from library food [foodId] ("slice"), for its re-log. */
    @Query(
        "SELECT unit FROM food_item WHERE libraryFoodId = :foodId AND deletedAt IS NULL " +
            "ORDER BY createdAt DESC LIMIT 1",
    )
    suspend fun lastUnit(foodId: String): String?

    /**
     * 006 A-27: the unit of each listed food's newest live item (one query for a whole list). Unit-less newest items
     * are skipped, like [lastUnit]'s ORDER BY takes the newest of any.
     */
    @Query(
        "SELECT i.libraryFoodId AS libraryFoodId, i.unit AS unit FROM food_item i WHERE i.deletedAt IS NULL " +
            "AND i.unit IS NOT NULL AND i.libraryFoodId IN (:foodIds) AND i.createdAt = (SELECT MAX(j.createdAt) " +
            "FROM food_item j WHERE j.libraryFoodId = i.libraryFoodId AND j.deletedAt IS NULL)",
    )
    suspend fun lastUnits(foodIds: List<String>): List<FoodUnit>

    /**
     * 006 A-3 (usual now): every live item of a live, counted entry since [since], with the entry's times and — for a
     * copy — its source's moment (A-8). A read-only join: no new table, column or index (D-58).
     */
    @Query(
        "SELECT i.libraryFoodId AS libraryFoodId, i.name AS name, e.id AS entryId, e.logicalDay AS logicalDay, " +
            "e.mealSlot AS mealSlot, e.loggedAt AS loggedAt, e.tzOffsetMin AS tzOffsetMin, e.createdAt AS createdAt, " +
            "e.copiedFromId AS copiedFromId, s.loggedAt AS sourceLoggedAt, s.tzOffsetMin AS sourceTzOffsetMin " +
            "FROM food_item i JOIN food_entry e ON e.id = i.entryId LEFT JOIN food_entry s ON s.id = e.copiedFromId " +
            "WHERE i.deletedAt IS NULL AND e.deletedAt IS NULL AND e.aiStatus IN ('NONE', 'CONFIRMED') " +
            // 008 FR-E34, A-12: an estimate is never learned and never suggested.
            "AND e.source != 'ESTIMATE' AND e.loggedAt >= :since",
    )
    suspend fun usualSince(since: Long): List<UsualRow>

    /** CR-15: the live items logged from a library food since [since] (the meal reminder's favorite). */
    @Query(
        "SELECT i.* FROM food_item i JOIN food_entry e ON e.id = i.entryId WHERE i.deletedAt IS NULL " +
            "AND e.deletedAt IS NULL AND i.libraryFoodId IS NOT NULL AND e.loggedAt >= :since",
    )
    suspend fun libraryItemsSince(since: Long): List<FoodItemEntity>

    @Query("DELETE FROM food_item")
    suspend fun clear()
}

@Dao
interface LibraryFoodDao : BaseDao<LibraryFoodEntity> {
    @Query(
        "SELECT * FROM library_food WHERE favorite = 1 AND deletedAt IS NULL AND archivedAt IS NULL " +
            "ORDER BY lastUsedAt DESC, useCount DESC",
    )
    fun observeFavorites(): Flow<List<LibraryFoodEntity>>

    @Query(
        "SELECT * FROM library_food WHERE deletedAt IS NULL AND archivedAt IS NULL AND lastUsedAt IS NOT NULL " +
            "ORDER BY lastUsedAt DESC LIMIT :limit",
    )
    fun observeRecents(limit: Int): Flow<List<LibraryFoodEntity>>

    /** T412 My foods: every live food, archived ones too (the screen filters, G23). */
    @Query("SELECT * FROM library_food WHERE deletedAt IS NULL ORDER BY favorite DESC, lastUsedAt DESC, name")
    fun observeLive(): Flow<List<LibraryFoodEntity>>

    @Query("SELECT * FROM library_food WHERE barcode = :barcode AND deletedAt IS NULL LIMIT 1")
    suspend fun byBarcode(barcode: String): LibraryFoodEntity?

    @Query("SELECT * FROM library_food WHERE id = :id")
    suspend fun get(id: String): LibraryFoodEntity?

    @Query("SELECT * FROM library_food")
    suspend fun all(): List<LibraryFoodEntity>

    @Query("DELETE FROM library_food")
    suspend fun clear()
}

@Dao
interface WaterEntryDao : BaseDao<WaterEntryEntity> {
    @Query("SELECT COALESCE(SUM(ml), 0) FROM water_entry WHERE logicalDay = :day AND deletedAt IS NULL")
    fun observeTotal(day: String): Flow<Int>

    @Query("SELECT * FROM water_entry WHERE id = :id")
    suspend fun get(id: String): WaterEntryEntity?

    @Query("SELECT * FROM water_entry WHERE logicalDay = :day AND deletedAt IS NULL ORDER BY loggedAt")
    fun observeDay(day: String): Flow<List<WaterEntryEntity>>

    /** CR-09: the live drinks of [day], once. */
    @Query("SELECT * FROM water_entry WHERE logicalDay = :day AND deletedAt IS NULL ORDER BY loggedAt")
    suspend fun liveOnDay(day: String): List<WaterEntryEntity>

    /** DR-04: tombstones since [since], newest first. */
    @Query("SELECT * FROM water_entry WHERE deletedAt IS NOT NULL AND deletedAt >= :since ORDER BY deletedAt DESC")
    suspend fun deletedSince(since: Long): List<WaterEntryEntity>

    /** G13: the drinks (live or not) linked to food entry [entryId] — they follow its delete, restore and move. */
    @Query("SELECT * FROM water_entry WHERE foodEntryId = :entryId")
    suspend fun forFoodEntry(entryId: String): List<WaterEntryEntity>

    /** T420b (G13): the drinks (live or not) owned by these food items (a Claude drink item). */
    @Query("SELECT * FROM water_entry WHERE foodItemId IN (:itemIds)")
    suspend fun forFoodItems(itemIds: List<String>): List<WaterEntryEntity>

    /** T414a/b/e: live drinks logged since [since] (+ last, the usual cups, the possible-duplicate check). */
    @Query("SELECT * FROM water_entry WHERE deletedAt IS NULL AND loggedAt >= :since ORDER BY loggedAt")
    suspend fun liveSince(since: Long): List<WaterEntryEntity>

    @Query("SELECT * FROM water_entry WHERE deletedAt IS NULL AND loggedAt >= :since ORDER BY loggedAt")
    fun observeLiveSince(since: Long): Flow<List<WaterEntryEntity>>

    /** DR-31: each day's total between [from] and [to] (yyyy-MM-dd), for the 7-day sparkline. */
    @Query(
        "SELECT logicalDay AS day, SUM(ml) AS ml FROM water_entry WHERE deletedAt IS NULL " +
            "AND logicalDay BETWEEN :from AND :to GROUP BY logicalDay",
    )
    fun observeDayTotals(from: String, to: String): Flow<List<DayMl>>

    @Query("SELECT * FROM water_entry")
    suspend fun all(): List<WaterEntryEntity>

    @Query("DELETE FROM water_entry")
    suspend fun clear()
}

/** DR-31: one day's drink total. */
data class DayMl(val day: String, val ml: Int)

@Dao
interface WeightEntryDao : BaseDao<WeightEntryEntity> {
    @Query("SELECT * FROM weight_entry WHERE deletedAt IS NULL ORDER BY logicalDay")
    fun observeAll(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entry WHERE logicalDay = :day AND deletedAt IS NULL LIMIT 1")
    suspend fun forDay(day: String): WeightEntryEntity?

    @Query("SELECT * FROM weight_entry WHERE deletedAt IS NULL ORDER BY logicalDay DESC LIMIT 1")
    fun observeLatest(): Flow<WeightEntryEntity?>

    /** 013 R-1 / PT-3: when the first live weigh-in was written (day 0 of a new plan), null with none. */
    @Query("SELECT MIN(createdAt) FROM weight_entry WHERE deletedAt IS NULL")
    fun observeFirstWrittenAt(): Flow<Long?>

    @Query("SELECT * FROM weight_entry WHERE id = :id")
    suspend fun get(id: String): WeightEntryEntity?

    /** DR-04: tombstones since [since], newest first. */
    @Query("SELECT * FROM weight_entry WHERE deletedAt IS NOT NULL AND deletedAt >= :since ORDER BY deletedAt DESC")
    suspend fun deletedSince(since: Long): List<WeightEntryEntity>

    @Query("SELECT * FROM weight_entry")
    suspend fun all(): List<WeightEntryEntity>

    @Query("DELETE FROM weight_entry")
    suspend fun clear()
}

@Dao
interface TargetHistoryDao : BaseDao<TargetHistoryEntity> {
    @Query("SELECT * FROM target_history WHERE deletedAt IS NULL ORDER BY weekStart DESC")
    fun observeAll(): Flow<List<TargetHistoryEntity>>

    @Query("SELECT * FROM target_history")
    suspend fun all(): List<TargetHistoryEntity>

    @Query("DELETE FROM target_history")
    suspend fun clear()
}

@Dao
interface MealWindowDao : BaseDao<MealWindowEntity> {
    @Query("SELECT * FROM meal_window WHERE deletedAt IS NULL ORDER BY startMin")
    fun observeAll(): Flow<List<MealWindowEntity>>

    @Query("SELECT * FROM meal_window")
    suspend fun all(): List<MealWindowEntity>

    @Query("DELETE FROM meal_window")
    suspend fun clear()
}

@Dao
interface WorkoutPlanDao : BaseDao<WorkoutPlanEntity> {
    @Query("SELECT * FROM workout_plan")
    suspend fun all(): List<WorkoutPlanEntity>

    @Query("DELETE FROM workout_plan")
    suspend fun clear()
}

@Dao
interface WorkoutLogDao : BaseDao<WorkoutLogEntity> {
    @Query("SELECT * FROM workout_log WHERE logicalDay = :day AND deletedAt IS NULL")
    fun observeDay(day: String): Flow<List<WorkoutLogEntity>>

    @Query("SELECT * FROM workout_log WHERE id = :id")
    suspend fun get(id: String): WorkoutLogEntity?

    /** DR-04: tombstones since [since], newest first. */
    @Query("SELECT * FROM workout_log WHERE deletedAt IS NOT NULL AND deletedAt >= :since ORDER BY deletedAt DESC")
    suspend fun deletedSince(since: Long): List<WorkoutLogEntity>

    @Query("SELECT * FROM workout_log")
    suspend fun all(): List<WorkoutLogEntity>

    @Query("DELETE FROM workout_log")
    suspend fun clear()
}

@Dao
interface MicroExerciseDao : BaseDao<MicroExerciseEntity> {
    @Query("SELECT * FROM micro_exercise")
    suspend fun all(): List<MicroExerciseEntity>

    @Query("DELETE FROM micro_exercise")
    suspend fun clear()
}

@Dao
interface MicroWorkoutLogDao : BaseDao<MicroWorkoutLogEntity> {
    @Query("SELECT * FROM micro_workout_log")
    suspend fun all(): List<MicroWorkoutLogEntity>

    @Query("DELETE FROM micro_workout_log")
    suspend fun clear()

    /** 015 A-11(a): the live logs from [since] (the MICRO chart counts the DONE ones). Read-only, no schema change. */
    @Query("SELECT * FROM micro_workout_log WHERE logicalDay >= :since AND deletedAt IS NULL")
    fun observeSince(since: String): Flow<List<MicroWorkoutLogEntity>>

    /** 015 A-43: the day of his first live micro log of any status — before it a MICRO day is unknown. */
    @Query("SELECT MIN(logicalDay) FROM micro_workout_log WHERE deletedAt IS NULL")
    fun observeFirstDay(): Flow<String?>

    /** F1-28: a row whose id already exists is left as it is (-1); one prompt's Done / Skip writes once. */
    @androidx.room.Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(row: MicroWorkoutLogEntity): Long
}

@Dao
interface StepDayDao : BaseDao<StepDayEntity> {
    @Query("SELECT * FROM step_day WHERE logicalDay = :day AND deletedAt IS NULL")
    fun observeDay(day: String): Flow<StepDayEntity?>

    /** 014 T670: the stored step days since [since] (the Steps full view). Read only. */
    @Query("SELECT * FROM step_day WHERE logicalDay >= :since AND deletedAt IS NULL")
    fun observeSince(since: String): Flow<List<StepDayEntity>>

    @Query("SELECT * FROM step_day")
    suspend fun all(): List<StepDayEntity>

    @Query("DELETE FROM step_day")
    suspend fun clear()
}

@Dao
interface ReminderConfigDao : BaseDao<ReminderConfigEntity> {
    @Query("SELECT * FROM reminder_config")
    suspend fun all(): List<ReminderConfigEntity>

    @Query("DELETE FROM reminder_config")
    suspend fun clear()
}

@Dao
interface CheckInDao : BaseDao<CheckInEntity> {
    @Query("SELECT * FROM check_in")
    suspend fun all(): List<CheckInEntity>

    @Query("DELETE FROM check_in")
    suspend fun clear()
}

@Dao
interface DayStatusDao : BaseDao<DayStatusEntity> {
    @Query("SELECT * FROM day_status WHERE logicalDay = :day AND deletedAt IS NULL")
    fun observeDay(day: String): Flow<DayStatusEntity?>

    /** The day's row, live or a tombstone (`logicalDay` is unique including tombstones, G8-29). */
    @Query("SELECT * FROM day_status WHERE logicalDay = :day")
    suspend fun byDay(day: String): DayStatusEntity?

    /** 008: live rows of [days] (the close-day sheet, the yesterday card, the consistency chip). */
    @Query("SELECT * FROM day_status WHERE logicalDay IN (:days) AND deletedAt IS NULL")
    suspend fun liveOnDays(days: List<String>): List<DayStatusEntity>

    /** 008 FR-E60: live rows since [since] (the logged-day rule reads states and skips). */
    @Query("SELECT * FROM day_status WHERE logicalDay >= :since AND deletedAt IS NULL")
    fun observeSince(since: String): Flow<List<DayStatusEntity>>

    @Query("SELECT * FROM day_status")
    suspend fun all(): List<DayStatusEntity>

    @Query("DELETE FROM day_status")
    suspend fun clear()
}

@Dao
interface FastLogDao : BaseDao<FastLogEntity> {
    @Query("SELECT * FROM fast_log")
    suspend fun all(): List<FastLogEntity>

    @Query("SELECT * FROM fast_log")
    fun observeAll(): Flow<List<FastLogEntity>>

    @Query("DELETE FROM fast_log")
    suspend fun clear()
}

@Dao
interface ClaudeMessageDao : BaseDao<ClaudeMessageEntity> {
    @Query("SELECT * FROM claude_message WHERE deletedAt IS NULL ORDER BY deliverAt DESC")
    fun observeAll(): Flow<List<ClaudeMessageEntity>>

    @Query("SELECT * FROM claude_message")
    suspend fun all(): List<ClaudeMessageEntity>

    @Query("SELECT * FROM claude_message WHERE id = :id")
    suspend fun byId(id: String): ClaudeMessageEntity?

    @Query("DELETE FROM claude_message")
    suspend fun clear()

    /*
     * SM-D-13 (G7): the notifier writes single-column UPDATEs, never a whole row read earlier — so it can't
     * overwrite a newer change (a reply, a restore) or bring back a row that is gone. Each returns rows changed.
     */

    /** An open message closes as EXPIRED (G24); closed states are final. */
    @Query(
        "UPDATE claude_message SET state = 'EXPIRED', updatedAt = :now " +
            "WHERE id = :id AND state IN ('NEW', 'NOTIFIED', 'READ')",
    )
    suspend fun expire(id: String, now: Long): Int

    /** NEW → NOTIFIED, saved before the notification is posted (SM-T-17); [stamp] = the WriteClock's updatedAt (B1). */
    @Query(
        "UPDATE claude_message SET state = 'NOTIFIED', notifiedAt = :now, updatedAt = :stamp " +
            "WHERE id = :id AND state = 'NEW'",
    )
    suspend fun markNotified(id: String, now: Long, stamp: Long): Int

    /** FR-086 outcome, written once. */
    @Query("UPDATE claude_message SET outcome = :outcome, updatedAt = :now WHERE id = :id AND outcome IS NULL")
    suspend fun recordOutcome(id: String, outcome: String, now: Long): Int

    /*
     * T449 (SM-D-13, SM-D-19, NEW-07): owner reactions are single-column UPDATEs too. A state moves only from the
     * states MessageLifecycle.canMove allows ([from]); closed states are final; a row that is gone stays gone.
     */

    /** Accept / dismiss / open: the new state, the FR-086 outcome and the first actedAt. */
    @Query(
        "UPDATE claude_message SET state = :to, outcome = :outcome, actedAt = COALESCE(actedAt, :now), " +
            "updatedAt = :stamp WHERE id = :id AND state IN (:from)",
    )
    suspend fun react(id: String, from: List<String>, to: String, outcome: String, now: Long, stamp: Long): Int

    /** An accept, with the proposal as accepted (`acceptedEdited`, G24). */
    @Query(
        "UPDATE claude_message SET state = 'ACCEPTED', outcome = 'ACTED', actedAt = COALESCE(actedAt, :now), " +
            "proposedChangeJson = :json, updatedAt = :stamp WHERE id = :id AND state IN (:from)",
    )
    suspend fun accept(id: String, from: List<String>, json: String?, now: Long, stamp: Long): Int

    /** Seen in the feed: NEW / NOTIFIED → READ, no outcome by itself (review M4). */
    @Query(
        "UPDATE claude_message SET state = 'READ', updatedAt = :stamp WHERE id = :id AND state IN ('NEW', 'NOTIFIED')",
    )
    suspend fun markRead(id: String, stamp: Long): Int

    /** A reply: an action; NEW / NOTIFIED become READ, any other state stays (closed states are final). */
    @Query(
        "UPDATE claude_message SET replyText = :text, outcome = 'ACTED', actedAt = COALESCE(actedAt, :now), " +
            "state = CASE WHEN state IN ('NEW', 'NOTIFIED') THEN 'READ' ELSE state END, updatedAt = :stamp " +
            "WHERE id = :id",
    )
    suspend fun reply(id: String, text: String, now: Long, stamp: Long): Int

    /** 👍 / 👎: an action; NEW / NOTIFIED become READ, any other state stays. */
    @Query(
        "UPDATE claude_message SET feedback = :feedback, outcome = 'ACTED', actedAt = COALESCE(actedAt, :now), " +
            "state = CASE WHEN state IN ('NEW', 'NOTIFIED') THEN 'READ' ELSE state END, updatedAt = :stamp " +
            "WHERE id = :id",
    )
    suspend fun feedback(id: String, feedback: String, now: Long, stamp: Long): Int
}

@Dao
interface WeeklySummaryDao : BaseDao<WeeklySummaryEntity> {
    @Query("SELECT * FROM weekly_summary")
    suspend fun all(): List<WeeklySummaryEntity>

    /** SM-T-17 (G5 `noticePostedAt`): the summary's notice was posted. */
    @Query("UPDATE weekly_summary SET noticePostedAt = :at WHERE id = :id AND noticePostedAt IS NULL")
    suspend fun markNoticePosted(id: String, at: Long): Int

    @Query("DELETE FROM weekly_summary")
    suspend fun clear()
}

@Dao
interface CoachNoteDao : BaseDao<CoachNoteEntity> {
    @Query("SELECT * FROM coach_note WHERE deletedAt IS NULL ORDER BY fetchedAt DESC LIMIT 1")
    fun observeLatest(): Flow<CoachNoteEntity?>

    @Query("SELECT * FROM coach_note")
    suspend fun all(): List<CoachNoteEntity>

    @Query("DELETE FROM coach_note")
    suspend fun clear()
}

@Dao
interface LifeModeDao : BaseDao<app.kalil.data.entity.LifeModeEntity> {
    @Query("SELECT * FROM life_mode ORDER BY startDay")
    suspend fun all(): List<app.kalil.data.entity.LifeModeEntity>

    @Query("SELECT * FROM life_mode ORDER BY startDay")
    fun observeAll(): Flow<List<app.kalil.data.entity.LifeModeEntity>>

    @Query("DELETE FROM life_mode")
    suspend fun clear()
}

@Dao
interface WeeklyStoryDao : BaseDao<app.kalil.data.entity.WeeklyStoryEntity> {
    @Query("SELECT * FROM weekly_story")
    suspend fun all(): List<app.kalil.data.entity.WeeklyStoryEntity>

    @Query("SELECT * FROM weekly_story WHERE deletedAt IS NULL ORDER BY weekStart DESC")
    fun observeLive(): Flow<List<app.kalil.data.entity.WeeklyStoryEntity>>

    @Query("DELETE FROM weekly_story")
    suspend fun clear()
}

/** 006 A-27: a food's last unit. */
data class FoodUnit(val libraryFoodId: String, val unit: String)

/** 006 A-3: one logged item with its entry's times (usual now). */
data class UsualRow(
    val libraryFoodId: String?,
    val name: String,
    val entryId: String,
    val logicalDay: String,
    val mealSlot: app.kalil.core.model.MealSlot,
    val loggedAt: Long,
    val tzOffsetMin: Int,
    val createdAt: Long,
    val copiedFromId: String?,
    val sourceLoggedAt: Long?,
    val sourceTzOffsetMin: Int?,
)
