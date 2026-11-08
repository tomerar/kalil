package app.kalil.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration

/**
 * 1 → 2 (002 T231, T234): two new tables, life_mode and weekly_story. Only CREATEs — every v1 row is
 * untouched. SQL copied from the exported schema 2.json.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `life_mode` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `mode` TEXT NOT NULL, `startDay` TEXT NOT NULL, " +
                "`plannedEndDay` TEXT, `endedDay` TEXT, `note` TEXT, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_life_mode_startDay` ON `life_mode` (`startDay`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `weekly_story` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `weekStart` TEXT NOT NULL, " +
                "`cardsJson` TEXT NOT NULL, `narrative` TEXT, `viewedAt` INTEGER, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_weekly_story_weekStart` ON `weekly_story` (`weekStart`)")
    }
}

/** All schema migrations, in order. Add MIGRATION_N_N+1 here with a MigrationTest (kalil-migration). */
val ALL_MIGRATIONS: List<Migration> = listOf(MIGRATION_1_2)

object KalilDatabaseFactory {
    /** Builds the on-disk database. Destructive fallback is intentionally NOT configured. */
    fun create(context: Context): KalilDatabase =
        Room.databaseBuilder(context, KalilDatabase::class.java, KalilDatabase.NAME)
            .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
            .build()
}
