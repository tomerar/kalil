package app.kalil.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration

/** All schema migrations, in order. Add MIGRATION_N_N+1 here with a MigrationTest (kalil-migration). */
val ALL_MIGRATIONS: List<Migration> = emptyList()

object KalilDatabaseFactory {
    /** Builds the on-disk database. Destructive fallback is intentionally NOT configured. */
    fun create(context: Context): KalilDatabase =
        Room.databaseBuilder(context, KalilDatabase::class.java, KalilDatabase.NAME)
            .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
            .build()
}
