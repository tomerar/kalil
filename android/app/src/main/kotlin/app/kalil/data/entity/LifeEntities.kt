package app.kalil.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.Versioned
import kotlinx.serialization.Serializable

/**
 * A stretch in a life mode (002 FR-D09, data-model.md › LifeMode). Days are logical days (yyyy-MM-dd);
 * [endedDay] = the day the owner went back to Normal, [plannedEndDay] = the last planned day (inclusive).
 */
@Serializable
@Entity(tableName = "life_mode", indices = [Index("startDay")])
data class LifeModeEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val mode: LifeMode,
    val startDay: String,
    val plannedEndDay: String? = null,
    val endedDay: String? = null,
    /** The owner's own words ("flu", "Eilat trip") — optional, never required. */
    val note: String? = null,
) : Versioned

/** The Weekly Story for the week starting [weekStart] (Monday), stored for later viewing (002 FR-D10). */
@Serializable
@Entity(tableName = "weekly_story", indices = [Index("weekStart")])
data class WeeklyStoryEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val weekStart: String,
    /** `WeeklyStory` JSON (cards + rough flag); new fields must have defaults. */
    val cardsJson: String,
    /** Claude's optional narrative (null = cards only — F18 M1). */
    val narrative: String? = null,
    /** First opened (null = new: Today offers it). */
    val viewedAt: Long? = null,
) : Versioned
