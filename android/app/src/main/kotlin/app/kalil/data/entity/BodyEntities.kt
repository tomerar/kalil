package app.kalil.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.ExerciseUnit
import app.kalil.core.model.FastKind
import app.kalil.core.model.FastStatus
import app.kalil.core.model.MealSlot
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.ReminderType
import app.kalil.core.model.Versioned
import app.kalil.core.model.WorkoutType
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "water_entry", indices = [Index("logicalDay")])
data class WaterEntryEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val loggedAt: Long,
    val tzOffsetMin: Int,
    val logicalDay: String,
    val ml: Int,
    /** v3 (G5, G12, G13): Drink code (water sparkling tea coffee coffee_milk milk juice soda diet_soda beer other). */
    @ColumnInfo(defaultValue = "water") val drink: String = "water",
    /** The food entry this caloric drink created (drink-side owner). */
    val foodEntryId: String? = null,
    /** The Claude item this drink came from (item-side owner). */
    val foodItemId: String? = null,
) : Versioned

/** One live weight per logical day — enforced by WeightRepository (partial unique, P0-08). */
@Serializable
@Entity(tableName = "weight_entry", indices = [Index("logicalDay")])
data class WeightEntryEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val logicalDay: String,
    val kg: Double,
    val source: MeasureSource = MeasureSource.MANUAL,
) : Versioned

@Serializable
@Entity(tableName = "target_history", indices = [Index("weekStart")])
data class TargetHistoryEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val weekStart: String,
    val estimatedTdee: Int,
    val targetKcal: Int,
    val completeDays: Int,
    val reason: String,
    val algorithmVersion: Int,
) : Versioned

@Serializable
@Entity(tableName = "meal_window")
data class MealWindowEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val name: String,
    val mealSlot: MealSlot,
    val startMin: Int,
    val endMin: Int,
    /** Bit 0 = Monday … bit 6 = Sunday (ISO order). 127 = every day. */
    val daysMask: Int = 127,
) : Versioned

@Serializable
@Entity(tableName = "workout_plan")
data class WorkoutPlanEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val daysMask: Int,
    val timeMin: Int,
    val type: WorkoutType,
    val minDurationMin: Int,
) : Versioned

@Serializable
@Entity(tableName = "workout_log", indices = [Index("logicalDay")])
data class WorkoutLogEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val logicalDay: String,
    val type: WorkoutType,
    val durationMin: Int,
    val distanceM: Int? = null,
    val note: String? = null,
    val source: MeasureSource = MeasureSource.MANUAL,
) : Versioned

@Serializable
@Entity(tableName = "micro_exercise")
data class MicroExerciseEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val name: String,
    val amount: Int,
    val unit: ExerciseUnit,
    val enabled: Boolean = true,
) : Versioned

@Serializable
@Entity(tableName = "micro_workout_log", indices = [Index("logicalDay")])
data class MicroWorkoutLogEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val loggedAt: Long,
    val logicalDay: String,
    val exerciseId: String,
    val amount: Int,
    val status: MicroStatus,
) : Versioned

@Serializable
@Entity(tableName = "step_day", indices = [Index("logicalDay", unique = true)])
data class StepDayEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val logicalDay: String,
    val steps: Int,
    /**
     * 009 FR-RX40/41 (NC-2 (a), schema 5): brisk walking minutes that day — minutes with ≥ 100 steps, max'ed with his
     * logged WALK/RUN minutes; null = not computed (before 1.8, or no per-minute data yet).
     */
    val walkMinutes: Int? = null,
) : Versioned

@Serializable
@Entity(tableName = "reminder_config")
data class ReminderConfigEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val type: ReminderType,
    val enabled: Boolean = true,
    val scheduleJson: String,
    val quietStartMin: Int,
    val quietEndMin: Int,
) : Versioned

@Serializable
@Entity(tableName = "check_in", indices = [Index("entryId")])
data class CheckInEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val loggedAt: Long,
    val reason: CheckInReason,
    val entryId: String? = null,
) : Versioned

@Serializable
@Entity(tableName = "day_status", indices = [Index("logicalDay", unique = true)])
data class DayStatusEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val logicalDay: String,
    /** Kept in sync by [app.kalil.data.repo.DayStatusRepository]: true ⇔ [state] is COMPLETE or FASTED (FR-E40). */
    val markedComplete: Boolean,
    /** v4 (008 FR-E40, D-72): how the day was closed; null = no state (a ≤ 1.6 row, or reopened). */
    val state: app.kalil.core.day.DayStateKind? = null,
    /** v4: the skipped `MealSlot` names, sorted, comma-separated (`SkippedSlots` codec); "" = none. */
    @ColumnInfo(defaultValue = "") val skippedSlots: String = "",
) : Versioned

@Serializable
@Entity(tableName = "fast_log")
data class FastLogEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val startAt: Long,
    val plannedEndAt: Long,
    val actualEndAt: Long? = null,
    val status: FastStatus,
    /** v3 (D-55, G15): PLANNED by the window or EARLY by "Start fast". */
    @ColumnInfo(defaultValue = "PLANNED") val kind: FastKind = FastKind.PLANNED,
) : Versioned
