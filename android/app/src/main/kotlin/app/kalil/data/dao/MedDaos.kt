package app.kalil.data.dao

import androidx.room.Dao
import androidx.room.Query
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedHungerEntity
import app.kalil.data.entity.MedSettingsEntity
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.data.entity.MedTaskEntity
import app.kalil.data.entity.MedicationEntity
import kotlinx.coroutines.flow.Flow

// 009 (schema 5): the module's DAOs. `all()` includes tombstones (backup); reads for screens hide them.

@Dao
interface MedSettingsDao : BaseDao<MedSettingsEntity> {
    @Query("SELECT * FROM med_settings")
    suspend fun all(): List<MedSettingsEntity>

    @Query("SELECT * FROM med_settings WHERE id = 'med' AND deletedAt IS NULL")
    suspend fun get(): MedSettingsEntity?

    @Query("SELECT * FROM med_settings WHERE id = 'med' AND deletedAt IS NULL")
    fun observe(): Flow<MedSettingsEntity?>

    @Query("DELETE FROM med_settings")
    suspend fun clear()
}

@Dao
interface MedicationDao : BaseDao<MedicationEntity> {
    @Query("SELECT * FROM medication")
    suspend fun all(): List<MedicationEntity>

    @Query("SELECT * FROM medication WHERE deletedAt IS NULL ORDER BY sortOrder, createdAt")
    suspend fun live(): List<MedicationEntity>

    @Query("SELECT * FROM medication WHERE deletedAt IS NULL ORDER BY sortOrder, createdAt")
    fun observeLive(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medication WHERE id = :id")
    suspend fun get(id: String): MedicationEntity?

    @Query("DELETE FROM medication")
    suspend fun clear()
}

@Dao
interface MedDoseDao : BaseDao<MedDoseEntity> {
    @Query("SELECT * FROM med_dose")
    suspend fun all(): List<MedDoseEntity>

    @Query("SELECT * FROM med_dose WHERE deletedAt IS NULL ORDER BY COALESCE(takenAt, dueAt, createdAt) DESC")
    suspend fun live(): List<MedDoseEntity>

    @Query("SELECT * FROM med_dose WHERE deletedAt IS NULL ORDER BY COALESCE(takenAt, dueAt, createdAt) DESC")
    fun observeLive(): Flow<List<MedDoseEntity>>

    @Query("SELECT * FROM med_dose WHERE id = :id")
    suspend fun get(id: String): MedDoseEntity?

    @Query("DELETE FROM med_dose")
    suspend fun clear()
}

@Dao
interface MedSideEffectDao : BaseDao<MedSideEffectEntity> {
    @Query("SELECT * FROM med_side_effect")
    suspend fun all(): List<MedSideEffectEntity>

    @Query("SELECT * FROM med_side_effect WHERE deletedAt IS NULL AND logicalDay >= :from ORDER BY logicalDay")
    fun observeSince(from: String): Flow<List<MedSideEffectEntity>>

    @Query("SELECT * FROM med_side_effect WHERE deletedAt IS NULL AND logicalDay >= :from ORDER BY logicalDay")
    suspend fun since(from: String): List<MedSideEffectEntity>

    @Query("SELECT * FROM med_side_effect WHERE id = :id")
    suspend fun get(id: String): MedSideEffectEntity?

    @Query("DELETE FROM med_side_effect")
    suspend fun clear()
}

@Dao
interface MedTaskDao : BaseDao<MedTaskEntity> {
    @Query("SELECT * FROM med_task")
    suspend fun all(): List<MedTaskEntity>

    @Query("SELECT * FROM med_task WHERE deletedAt IS NULL")
    suspend fun live(): List<MedTaskEntity>

    @Query("SELECT * FROM med_task WHERE deletedAt IS NULL")
    fun observeLive(): Flow<List<MedTaskEntity>>

    @Query("SELECT * FROM med_task WHERE id = :id")
    suspend fun get(id: String): MedTaskEntity?

    @Query("DELETE FROM med_task")
    suspend fun clear()
}

/** 016 (schema 7): hunger answers, one per logical day (FR-MA82). */
@Dao
interface MedHungerDao : BaseDao<MedHungerEntity> {
    @Query("SELECT * FROM med_hunger")
    suspend fun all(): List<MedHungerEntity>

    @Query("SELECT * FROM med_hunger WHERE deletedAt IS NULL ORDER BY logicalDay")
    suspend fun live(): List<MedHungerEntity>

    @Query("SELECT * FROM med_hunger WHERE deletedAt IS NULL ORDER BY logicalDay")
    fun observeLive(): Flow<List<MedHungerEntity>>

    @Query("SELECT * FROM med_hunger WHERE id = :id")
    suspend fun get(id: String): MedHungerEntity?

    @Query("DELETE FROM med_hunger")
    suspend fun clear()
}
