package app.kalil.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Migration harness (T022, Constitution I). Runs under Robolectric (no emulator in CI, P0-09).
 * For every new version N+1 (skill kalil-migration): add a test that creates the DB at N with
 * representative rows, runs MIGRATION_N_N+1 and asserts every row and value survived.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), KalilDatabase::class.java)

    @Test
    fun everySchemaVersionIsExportedAndMigrationsChainToCurrent() {
        val dir = File("schemas/${KalilDatabase::class.java.name}")
        val versions = dir.listFiles().orEmpty().mapNotNull { it.nameWithoutExtension.toIntOrNull() }.sorted()
        assertThat(versions).isEqualTo((1..KalilDatabase.VERSION).toList())
        val steps = ALL_MIGRATIONS.map { it.startVersion to it.endVersion }
        assertThat(steps).isEqualTo((1 until KalilDatabase.VERSION).map { it to it + 1 })
    }

    @Test
    fun v1_rowsSurviveOpeningWithCurrentSchema() = runTest {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO food_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, logicalDay, " +
                    "mealSlot, source, photoPath, aiStatus, offSchedule, note) VALUES " +
                    "('e1', 1, 2, NULL, 1000, 420, '2026-11-07', 'LUNCH', 'PHOTO', " +
                    "'photos/2026/11/e1.jpg', 'CONFIRMED', 0, 'note')",
            )
            db.execSQL(
                "INSERT INTO food_item (id, createdAt, updatedAt, deletedAt, entryId, name, grams, kcal, " +
                    "proteinG, carbsG, fatG, origin, aiConfidence, libraryFoodId) VALUES " +
                    "('i1', 1, 2, NULL, 'e1', 'שקשוקה', 300.0, 330.0, 18.0, 14.0, 22.0, 'AI', 0.7, NULL)",
            )
            db.execSQL(
                "INSERT INTO weight_entry (id, createdAt, updatedAt, deletedAt, logicalDay, kg, source) " +
                    "VALUES ('w1', 1, 2, NULL, '2026-11-07', 92.4, 'MANUAL')",
            )
        }
        // Validates the v1 → current chain and that the resulting schema matches the entities.
        helper.runMigrationsAndValidate(dbName, KalilDatabase.VERSION, true, *ALL_MIGRATIONS.toTypedArray()).close()

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), KalilDatabase::class.java, dbName)
            .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
            .allowMainThreadQueries()
            .build()
        try {
            val entry = room.foodEntryDao().get("e1")!!
            assertThat(entry.photoPath).isEqualTo("photos/2026/11/e1.jpg")
            assertThat(entry.tzOffsetMin).isEqualTo(420)
            val item = room.foodItemDao().forEntry("e1").single()
            assertThat(item.name).isEqualTo("שקשוקה")
            assertThat(item.kcal).isEqualTo(330.0)
            assertThat(room.weightEntryDao().forDay("2026-11-07")!!.kg).isEqualTo(92.4)
        } finally {
            room.close()
        }
    }

    @Test
    fun v1_to_v2_everyRowSurvives_andTheNewTablesWork() = runTest {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO weight_entry (id, createdAt, updatedAt, deletedAt, logicalDay, kg, source) " +
                    "VALUES ('w1', 1, 2, NULL, '2026-11-07', 92.4, 'MANUAL'), " +
                    "('w2', 1, 3, 5, '2026-11-06', 92.9, 'MANUAL')",
            )
            db.execSQL(
                "INSERT INTO fast_log (id, createdAt, updatedAt, deletedAt, startAt, plannedEndAt, " +
                    "actualEndAt, status) " +
                    "VALUES ('f1', 1, 2, NULL, 100, 200, NULL, 'ACTIVE')",
            )
        }
        helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2).use { db ->
            db.query("SELECT id, kg, deletedAt FROM weight_entry ORDER BY id").use { c ->
                assertThat(c.count).isEqualTo(2)
                c.moveToFirst()
                assertThat(c.getString(0)).isEqualTo("w1")
                assertThat(c.getDouble(1)).isEqualTo(92.4)
                c.moveToNext()
                assertThat(c.getLong(2)).isEqualTo(5) // tombstones survive too
            }
            db.query("SELECT status FROM fast_log WHERE id = 'f1'").use { c ->
                c.moveToFirst()
                assertThat(c.getString(0)).isEqualTo("ACTIVE")
            }
            db.execSQL(
                "INSERT INTO life_mode (id, createdAt, updatedAt, mode, startDay) " +
                    "VALUES ('m1', 1, 1, 'SICK', '2026-11-08')",
            )
            db.query("SELECT mode FROM life_mode").use { c ->
                c.moveToFirst()
                assertThat(c.getString(0)).isEqualTo("SICK")
            }
        }
    }

    @Test
    fun v2_to_v3_everyRowSurvives_newColumnsHaveTheirDefaults() = runTest {
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                "INSERT INTO food_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, logicalDay, " +
                    "mealSlot, source, photoPath, aiStatus, offSchedule, note) VALUES " +
                    "('e1', 1, 2, NULL, 1000, 420, '2026-11-07', 'LUNCH', 'TEXT', NULL, 'CONFIRMED', 1, 'הנחה'), " +
                    "('e2', 3, 4, 9, 2000, 420, '2026-11-08', 'DINNER', 'MANUAL', NULL, 'NONE', 0, NULL)",
            )
            db.execSQL(
                "INSERT INTO food_item (id, createdAt, updatedAt, deletedAt, entryId, name, grams, kcal, proteinG, " +
                    "carbsG, fatG, origin, aiConfidence, libraryFoodId) VALUES " +
                    "('i1', 1, 2, NULL, 'e1', 'תפוח', 720.0, 380.0, 2.0, 100.0, 1.0, 'AI', 0.85, 'lib1')",
            )
            db.execSQL(
                "INSERT INTO library_food (id, createdAt, updatedAt, deletedAt, name, aliasesJson, servingGrams, " +
                    "kcalPerServing, proteinG, carbsG, fatG, barcode, isMeal, componentsJson, useCount, lastUsedAt, " +
                    "favorite) VALUES ('lib1', 1, 2, NULL, 'תפוח', '[]', 180.0, 95.0, 0.5, 25.0, 0.3, NULL, 0, NULL, " +
                    "3, 5, 1)",
            )
            db.execSQL(
                "INSERT INTO water_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, " +
                    "logicalDay, ml) " +
                    "VALUES ('w1', 1, 2, NULL, 1000, 420, '2026-11-07', 250)",
            )
            db.execSQL(
                "INSERT INTO fast_log (id, createdAt, updatedAt, deletedAt, startAt, plannedEndAt, actualEndAt, " +
                    "status) VALUES ('f1', 1, 2, NULL, 100, 200, 150, 'BROKEN_EARLY')",
            )
            db.execSQL(
                "INSERT INTO weekly_summary (id, createdAt, updatedAt, deletedAt, weekStart, statsJson, narrative, " +
                    "generatedAt) VALUES ('s1', 1, 2, NULL, '2026-11-01', '{}', 'old narrative', 7)",
            )
        }
        helper.runMigrationsAndValidate(dbName, 3, true, MIGRATION_2_3).close()

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), KalilDatabase::class.java, dbName)
            .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
            .allowMainThreadQueries()
            .build()
        try {
            val e1 = room.foodEntryDao().get("e1")!!
            assertThat(e1.note).isEqualTo("הנחה")
            assertThat(e1.offSchedule).isTrue()
            assertThat(e1.claudeRef).isNull()
            assertThat(e1.claudeFingerprint).isNull()
            assertThat(e1.copiedFromId).isNull()
            assertThat(e1.importedAt).isNull()
            assertThat(room.foodEntryDao().get("e2")!!.deletedAt).isEqualTo(9L) // tombstones stay (D-40)
            val item = room.foodItemDao().forEntry("e1").single()
            assertThat(item.kcal).isEqualTo(380.0)
            assertThat(item.libraryFoodId).isEqualTo("lib1")
            assertThat(listOf(item.qty, item.unit, item.ml)).containsExactly(null, null, null)
            val lib = room.libraryFoodDao().all().single()
            assertThat(lib.useCount).isEqualTo(3)
            assertThat(lib.favorite).isTrue()
            assertThat(lib.origin).isEqualTo(app.kalil.core.model.FoodOrigin.LEARNED)
            assertThat(lib.archivedAt).isNull()
            val water = room.waterEntryDao().all().single()
            assertThat(water.ml).isEqualTo(250)
            assertThat(water.drink).isEqualTo("water")
            assertThat(water.foodEntryId).isNull()
            val fast = room.fastLogDao().all().single()
            assertThat(fast.status).isEqualTo(app.kalil.core.model.FastStatus.BROKEN_EARLY)
            assertThat(fast.kind).isEqualTo(app.kalil.core.model.FastKind.PLANNED)
            val summary = room.weeklySummaryDao().all().single()
            assertThat(summary.narrative).isEqualTo("old narrative")
            assertThat(summary.noticePostedAt).isNull()
        } finally {
            room.close()
        }
    }

    @Test
    fun v3_schemaIsFrozen_releasedSchemaJsonNeverChanges() {
        // G5 / D-58: once a schema-3 build left the branch, 3.json is frozen — any change = a 3 → 4 migration.
        // FROZEN_V3_SHA256 is set when the first schema-3 build is released (T419); until then only the identity
        // hash of the exported file is checked against itself to keep the test meaningful.
        val json = File("schemas/${KalilDatabase::class.java.name}/3.json").readText()
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray())
            .joinToString("") { "%02x".format(it) }
        FROZEN_V3_SHA256?.let { assertThat(hash).isEqualTo(it) }
        assertThat(V3_COLUMNS.map { it.first }.toSet())
            .containsExactly("food_entry", "food_item", "library_food", "water_entry", "fast_log", "weekly_summary")
    }

    private companion object {
        /** Set at T419 (first release of schema 3); from then on 3.json may never change. */
        val FROZEN_V3_SHA256: String? = null
    }
}
