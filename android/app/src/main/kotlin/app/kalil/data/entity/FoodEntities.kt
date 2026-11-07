package app.kalil.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.Versioned
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "food_entry", indices = [Index("logicalDay")])
data class FoodEntryEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val loggedAt: Long,
    val tzOffsetMin: Int,
    val logicalDay: String,
    val mealSlot: MealSlot,
    val source: FoodSource,
    val photoPath: String? = null,
    val aiStatus: AiStatus = AiStatus.NONE,
    val offSchedule: Boolean = false,
    val note: String? = null,
) : Versioned

/**
 * Items of an entry. The FK has no cascade: deletes are soft (tombstones) so they propagate
 * through backups; hard purge after 30 days removes items before entries.
 */
@Serializable
@Entity(
    tableName = "food_item",
    indices = [Index("entryId"), Index("libraryFoodId")],
    foreignKeys = [ForeignKey(entity = FoodEntryEntity::class, parentColumns = ["id"], childColumns = ["entryId"])],
)
data class FoodItemEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val entryId: String,
    val name: String,
    val grams: Double? = null,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val origin: ItemOrigin,
    val aiConfidence: Double? = null,
    val libraryFoodId: String? = null,
) : Versioned

/** The owner's own foods and meals with corrected nutrition (FR-005). */
@Serializable
@Entity(tableName = "library_food", indices = [Index("barcode"), Index("name")])
data class LibraryFoodEntity(
    @PrimaryKey override val id: String,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val deletedAt: Long? = null,
    val name: String,
    /** JSON array of alternative names (e.g. English + Hebrew). */
    val aliasesJson: String = "[]",
    val servingGrams: Double? = null,
    val kcalPerServing: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val barcode: String? = null,
    val isMeal: Boolean = false,
    /** JSON array of component items for saved meals. */
    val componentsJson: String? = null,
    val useCount: Int = 0,
    val lastUsedAt: Long? = null,
    val favorite: Boolean = false,
) : Versioned
