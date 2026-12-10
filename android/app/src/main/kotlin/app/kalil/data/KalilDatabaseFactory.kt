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

/**
 * 4 → 5 (009 T561a, D-81, R53): CREATE TABLE / CREATE INDEX for the medication module's five tables (SQL copied from
 * the exported 5.json, the [MIGRATION_1_2] pattern) and one nullable ADD COLUMN (`step_day.walkMinutes`, NC-2 (a)).
 * No data rewrite: every v4 row and value is untouched. Schema 4 stays frozen (`FROZEN_V4_SHA256`).
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        V5_TABLES.forEach { db.execSQL(it) }
        V5_COLUMNS.forEach { (table, column) -> db.execSQL("ALTER TABLE `$table` ADD COLUMN $column") }
    }
}

/** The v5 tables and indexes (009 plan §1), exactly as 5.json creates them — data-model.md › Schema v5. */
internal val V5_TABLES: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `med_settings` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
        "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `enabled` INTEGER NOT NULL, `enabledAt` INTEGER, " +
        "`introSeenAt` INTEGER, `lastSummaryTo` TEXT, `summaryOffers` TEXT NOT NULL DEFAULT '', " +
        "`offRangesJson` TEXT NOT NULL DEFAULT '[]', PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `medication` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
        "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `name` TEXT NOT NULL, `form` TEXT NOT NULL, " +
        "`schedule` TEXT NOT NULL, `weekday` INTEGER, `timeMin` INTEGER, `doseText` TEXT NOT NULL, " +
        "`doseChangesJson` TEXT NOT NULL DEFAULT '[]', `instructions` TEXT, `leafletUrl` TEXT, " +
        "`startDay` TEXT NOT NULL, `endedDay` TEXT, `sitesOff` TEXT NOT NULL DEFAULT '', " +
        "`reminderOn` INTEGER NOT NULL, `notifSlot` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
        "PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `med_dose` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
        "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `medicationId` TEXT NOT NULL, " +
        "`logicalDay` TEXT NOT NULL, `dueAt` INTEGER, `takenAt` INTEGER, `status` TEXT, `doseText` TEXT NOT NULL, " +
        "`site` TEXT, `note` TEXT, " +
        "PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_med_dose_medicationId_dueAt` ON `med_dose` (`medicationId`, `dueAt`)",
    "CREATE TABLE IF NOT EXISTS `med_side_effect` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
        "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `logicalDay` TEXT NOT NULL, `loggedAt` INTEGER NOT NULL, " +
        "`symptom` TEXT NOT NULL, `severity` TEXT NOT NULL, `note` TEXT, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_med_side_effect_logicalDay` ON `med_side_effect` (`logicalDay`)",
    "CREATE TABLE IF NOT EXISTS `med_task` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
        "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `kind` TEXT NOT NULL, `title` TEXT, `dueDay` TEXT, " +
        "`remindDaysBefore` INTEGER, `remindAtMin` INTEGER, `repeatMonths` INTEGER, `doneAt` INTEGER, `note` TEXT, " +
        "PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_med_task_dueDay` ON `med_task` (`dueDay`)",
)

/** The v5 column (009 FR-RX40, NC-2 (a)), as `table to "column definition"`. */
internal val V5_COLUMNS: List<Pair<String, String>> = listOf(
    "step_day" to "`walkMinutes` INTEGER",
)

/**
 * 5 → 6 (011 T602, D-88, STEP 0 A-2/A-3): CREATE TABLE `change_journal` + its 3 indexes, exactly as 6.json creates
 * them. Nothing else: every v5 row and value is untouched. Schema 5 stays frozen (`FROZEN_V5_SHA256`).
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        V6_TABLES.forEach { db.execSQL(it) }
    }
}

/** The v6 table and indexes (011 data-model §1), exactly as 6.json creates them. */
internal val V6_TABLES: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `change_journal` (`id` TEXT NOT NULL, `groupId` TEXT NOT NULL, " +
        "`at` INTEGER NOT NULL, `madeDay` TEXT NOT NULL, `logicalDay` TEXT NOT NULL, `area` TEXT NOT NULL, " +
        "`kind` TEXT NOT NULL, " +
        "`source` TEXT NOT NULL, `tableName` TEXT NOT NULL, `rowId` TEXT NOT NULL, `role` TEXT NOT NULL, " +
        "`beforeJson` TEXT, `afterJson` TEXT, `afterUpdatedAt` INTEGER, `summaryJson` TEXT NOT NULL, " +
        "`revertsGroupId` TEXT, `dismissedAt` INTEGER, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_change_journal_logicalDay_at` ON `change_journal` (`logicalDay`, `at`)",
    "CREATE INDEX IF NOT EXISTS `index_change_journal_groupId` ON `change_journal` (`groupId`)",
    "CREATE INDEX IF NOT EXISTS `index_change_journal_madeDay_at` ON `change_journal` (`madeDay`, `at`)",
)

/**
 * 6 → 7 (016 T721, FR-MA120, plan §2.1): additive only — seven nullable/defaulted `medication` columns, one nullable
 * `med_dose` column and the `med_hunger` table + index, exactly as 7.json creates them. No data rewrite: every v6 row
 * and value is untouched; `ingredient` is never filled by parsing (D-80). Schema 6 stays frozen (`FROZEN_V6_SHA256`).
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        V7_COLUMNS.forEach { (table, column) -> db.execSQL("ALTER TABLE `$table` ADD COLUMN $column") }
        V7_TABLES.forEach { db.execSQL(it) }
    }
}

/** The v7 columns (016 plan §2.1), as `table to "column definition"`, in entity order. */
internal val V7_COLUMNS: List<Pair<String, String>> = listOf(
    "medication" to "`ingredient` TEXT",
    "medication" to "`doseMg` REAL",
    "medication" to "`eveOn` INTEGER NOT NULL DEFAULT 1",
    "medication" to "`eveMin` INTEGER NOT NULL DEFAULT 1200",
    "medication" to "`supplyPerPack` INTEGER",
    "medication" to "`supplyCount` INTEGER",
    "medication" to "`supplySetAt` INTEGER",
    "med_dose" to "`doseMg` REAL",
)

/** The v7 table and index (016 plan §2.1), exactly as 7.json creates them. */
internal val V7_TABLES: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `med_hunger` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
        "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `logicalDay` TEXT NOT NULL, `value` INTEGER NOT NULL, " +
        "PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_med_hunger_logicalDay` ON `med_hunger` (`logicalDay`)",
)

/** All schema migrations, in order. Add MIGRATION_N_N+1 here with a MigrationTest (kalil-migration). */
val ALL_MIGRATIONS: List<Migration> =
    listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)

object KalilDatabaseFactory {
    /**
     * Builds the on-disk database. Destructive fallback is intentionally NOT configured. 012 FR-W70: a damaged file is
     * moved aside, never deleted ([app.kalil.data.corrupt.SafeOpenHelperFactory]).
     */
    fun create(context: Context): KalilDatabase {
        val files = context.filesDir
        app.kalil.data.corrupt.CorruptionState.attach(files)
        return Room.databaseBuilder(context, KalilDatabase::class.java, KalilDatabase.NAME)
            .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
            .openHelperFactory(app.kalil.data.corrupt.SafeOpenHelperFactory(files))
            .build()
    }
}
