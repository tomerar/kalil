package app.kalil.data.dao

import androidx.room.Upsert

/** Writes shared by every table. Reads that hide tombstones live in each DAO. */
interface BaseDao<T> {
    @Upsert
    suspend fun upsert(row: T)

    @Upsert
    suspend fun upsertAll(rows: List<T>)
}
