package app.kalil.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration

/** All schema migrations, in order. Add MIGRATION_N_N+1 here with a MigrationTest (kalil-migration). */
val ALL_MIGRATIONS: Array<Migration> = emptyArray()

object KalilDatabaseFactory {
    /** Builds the on-disk database. Destructive fallback is intentionally NOT configured. */
    fun create(context: Context): KalilDatabase =
        Room.databaseBuilder(context, KalilDatabase::class.java, KalilDatabase.NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
}
