package app.kalil.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.Versioned
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "food_entry", indices = [Index("logicalDay"), Index("claudeFingerprint")])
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
    /**
     * v3 (G5, D-58): Claude's meal id (contract `ref`, never an `ex-` example) — a correction with the same ref
     * updates (G10).
     */
    val claudeRef: String? = null,
    /** The imported block's fingerprint; non-unique index, duplicate check within 24 h (G9). */
    val claudeFingerprint: String? = null,
    /** Set on a copy / duplicate / "כמו אתמול" (G19); such entries never teach meal times (G14). */
    val copiedFromId: String? = null,
    /** When a Claude meal was imported; edited after import ⇔ updatedAt > importedAt (G10). */
    val importedAt: Long? = null,
) : Versioned

/**
 * Items of an entry. The FK has no cascade: deletes are soft (tombstones) so they propagate
 * through backups and are kept (D-40).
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
    /** v3 (G5): Count and unit as logged ("4 piece"); unit ∈ piece g ml cup tbsp slice serving. */
    val qty: Double? = null,
    val unit: String? = null,
    /** A drink item's volume — linked to its water_entry (G13). */
    val ml: Double? = null,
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
    /**
     * v3 (G5, G23): `per100g` (values per 100 g, servingGrams = 100) or `perServing`; null = legacy (per
     * servingGrams).
     */
    val basis: String? = null,
    /** Named portions `[{"name","grams"}]`. */
    val servingsJson: String? = null,
    /** Hidden from recents, search and My foods; past entries keep their values. */
    val archivedAt: Long? = null,
    /** A recipe's total cooked weight (values are for the whole recipe). */
    val totalGrams: Double? = null,
    @ColumnInfo(defaultValue = "LEARNED") val origin: FoodOrigin = FoodOrigin.LEARNED,
    /** Quick-log: the last amount used (G23). */
    val lastQty: Double? = null,
    val lastGrams: Double? = null,
) : Versioned
