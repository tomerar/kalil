package app.kalil.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.kalil.core.model.FastingMode
import app.kalil.core.model.Language
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.model.Versioned
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Mode
import app.kalil.core.target.Sex
import kotlinx.serialization.Serializable

/** Single row (id = [ProfileEntity.SINGLETON_ID]). Current weight lives in weight_entry (P0-07). */
@Serializable
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey override val id: String = SINGLETON_ID,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val sex: Sex,
    val birthYear: Int,
    val heightCm: Double,
    val activityLevel: ActivityLevel,
    val goalWeightKg: Double,
    val paceKgPerWeek: Double,
    val calorieFloorKcal: Int = 1500,
    val dayStartHour: Int = 4,
    val mode: Mode = Mode.LOSS,
    val manualTargetKcal: Int? = null,
    val proteinTargetG: Int,
    val waterGoalMl: Int = 2500,
    val stepGoal: Int = 8000,
    val language: Language = Language.EN,
    val notificationIntensity: NotificationIntensity = NotificationIntensity.INTENSE,
) : Versioned {
    companion object {
        const val SINGLETON_ID = "profile"
    }
}

/** Single row (id = [FastingConfigEntity.SINGLETON_ID]). */
@Serializable
@Entity(tableName = "fasting_config")
data class FastingConfigEntity(
    @PrimaryKey override val id: String = SINGLETON_ID,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val mode: FastingMode = FastingMode.OFF,
    val cutoffMin: Int? = null,
    val windowStartMin: Int? = null,
    val windowEndMin: Int? = null,
    val preset: String? = null,
) : Versioned {
    companion object {
        const val SINGLETON_ID = "fasting"
    }
}
