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

/**
 * 2 → 3 (004 T410, G5, D-58): only ADD COLUMN (nullable, or NOT NULL with a DEFAULT matching
 * `@ColumnInfo(defaultValue)`) and one non-unique index — every v2 row and value is untouched. Schema 3 is frozen
 * once a build with it leaves the branch; later columns go in 3 → 4.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        V3_COLUMNS.forEach { (table, column) -> db.execSQL("ALTER TABLE `$table` ADD COLUMN $column") }
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_food_entry_claudeFingerprint` ON `food_entry` (`claudeFingerprint`)",
        )
    }
}

/** The v3 columns (G5), as `table to "column definition"` — the same list data-model.md documents. */
internal val V3_COLUMNS: List<Pair<String, String>> = listOf(
    "food_entry" to "`claudeRef` TEXT",
    "food_entry" to "`claudeFingerprint` TEXT",
    "food_entry" to "`copiedFromId` TEXT",
    "food_entry" to "`importedAt` INTEGER",
    "food_item" to "`qty` REAL",
    "food_item" to "`unit` TEXT",
    "food_item" to "`ml` REAL",
    "library_food" to "`basis` TEXT",
    "library_food" to "`servingsJson` TEXT",
    "library_food" to "`archivedAt` INTEGER",
    "library_food" to "`totalGrams` REAL",
    "library_food" to "`origin` TEXT NOT NULL DEFAULT 'LEARNED'",
    "library_food" to "`lastQty` REAL",
    "library_food" to "`lastGrams` REAL",
    "water_entry" to "`drink` TEXT NOT NULL DEFAULT 'water'",
    "water_entry" to "`foodEntryId` TEXT",
    "water_entry" to "`foodItemId` TEXT",
    "fast_log" to "`kind` TEXT NOT NULL DEFAULT 'PLANNED'",
    "weekly_summary" to "`noticePostedAt` INTEGER",
)

/**
 * 3 → 4 (008 T541a, D-72, R41): only ADD COLUMN on `day_status` — a nullable `state` and `skippedSlots` NOT NULL
 * DEFAULT '' (matching `@ColumnInfo(defaultValue = "")`); no index, no data rewrite. A v3 row with
 * `markedComplete = 1` reads as COMPLETE by rule (`DayState.of`). Schema 3 stays frozen (`FROZEN_V3_SHA256`).
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        V4_COLUMNS.forEach { (table, column) -> db.execSQL("ALTER TABLE `$table` ADD COLUMN $column") }
    }
}

/** The v4 columns (008 FR-E40), as `table to "column definition"` — the same list data-model.md documents. */
internal val V4_COLUMNS: List<Pair<String, String>> = listOf(
    "day_status" to "`state` TEXT",
    "day_status" to "`skippedSlots` TEXT NOT NULL DEFAULT ''",
)

/** All schema migrations, in order. Add MIGRATION_N_N+1 here with a MigrationTest (kalil-migration). */
val ALL_MIGRATIONS: List<Migration> = listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

object KalilDatabaseFactory {
    /** Builds the on-disk database. Destructive fallback is intentionally NOT configured. */
    fun create(context: Context): KalilDatabase =
        Room.databaseBuilder(context, KalilDatabase::class.java, KalilDatabase.NAME)
            .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
            .build()
}
