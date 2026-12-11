package app.kalil.data

import android.app.Instrumentation
import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kalil.backup.BackupSerializer
import app.kalil.backup.RestoreMode
import app.kalil.core.food.CopyPlan
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Migration harness (T022, Constitution I). Runs under Robolectric (no emulator in CI, P0-09).
 * For every new version N+1 (skill kalil-migration): add a test that creates the DB at N with
 * representative rows, runs MIGRATION_N_N+1 and asserts every row and value survived.
 */
@Suppress("LargeClass") // one harness, one test set per schema version (kalil-migration)
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    /**
     * BUG-201: Room's `SupportSQLiteDriver.open` compares the configured name and the requested path after their last
     * `/`. On Windows the helper requests `getDatabasePath(name).absolutePath` (backslashes), so a plain name never
     * matches. The helper gets the same file's absolute path as its name (identical on Linux): the driver sees one
     * string on both sides, and Room below still opens [dbName] — the same file.
     */
    private val helperName: String =
        ApplicationProvider.getApplicationContext<Context>().getDatabasePath(dbName).absolutePath

    private val real = InstrumentationRegistry.getInstrumentation()

    private val instrumentation = object : Instrumentation() {
        override fun getContext(): Context = real.context

        override fun getTargetContext(): Context = object : ContextWrapper(real.targetContext) {
            override fun getDatabasePath(name: String): File =
                File(name).takeIf { it.isAbsolute } ?: super.getDatabasePath(name)

            override fun deleteDatabase(name: String): Boolean =
                if (File(name).isAbsolute) SQLiteDatabase.deleteDatabase(File(name)) else super.deleteDatabase(name)
        }
    }

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, KalilDatabase::class.java)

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
        helper.createDatabase(helperName, 1).use { db ->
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
        helper.runMigrationsAndValidate(helperName, KalilDatabase.VERSION, true, *ALL_MIGRATIONS.toTypedArray()).close()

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
        helper.createDatabase(helperName, 1).use { db ->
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
        helper.runMigrationsAndValidate(helperName, 2, true, MIGRATION_1_2).use { db ->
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
        helper.createDatabase(helperName, 2).use { db ->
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
        helper.runMigrationsAndValidate(helperName, 3, true, MIGRATION_2_3).close()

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
    fun `T417 a 1_3 database file - v2 to v3, then the 1_4 features, backup v2 and restore keep every row`() = runTest {
        helper.createDatabase(helperName, 2).use { db ->
            // As 1.3.0 wrote it: a Claude import (TEXT, no ref), a manual meal, a tombstone, water, a learned food.
            db.execSQL(
                "INSERT INTO food_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, logicalDay, " +
                    "mealSlot, source, photoPath, aiStatus, offSchedule, note) VALUES " +
                    "('e1', 1, 2, NULL, 1794034800000, 420, '2026-11-07', 'LUNCH', 'TEXT', NULL, 'CONFIRMED', 0, " +
                    "'Claude'), " +
                    "('e2', 3, 4, NULL, 1793948400000, 420, '2026-11-06', 'DINNER', 'MANUAL', NULL, 'NONE', 0, " +
                    "NULL), " +
                    "('e3', 5, 6, 7, 1793948400000, 420, '2026-11-06', 'SNACK', 'MANUAL', NULL, 'NONE', 0, NULL)",
            )
            db.execSQL(
                "INSERT INTO food_item (id, createdAt, updatedAt, deletedAt, entryId, name, grams, kcal, proteinG, " +
                    "carbsG, fatG, origin, aiConfidence, libraryFoodId) VALUES " +
                    "('i1', 1, 2, NULL, 'e1', 'חומוס', 200.0, 330.0, 16.0, 28.0, 18.0, 'AI', 0.8, NULL), " +
                    "('i2', 3, 4, NULL, 'e2', 'Pasta', 300.0, 480.0, 16.0, 90.0, 6.0, 'MANUAL', NULL, NULL), " +
                    "('i3', 5, 6, 7, 'e3', 'Cookie', 30.0, 140.0, 2.0, 20.0, 6.0, 'MANUAL', NULL, NULL)",
            )
            db.execSQL(
                "INSERT INTO library_food (id, createdAt, updatedAt, deletedAt, name, aliasesJson, servingGrams, " +
                    "kcalPerServing, proteinG, carbsG, fatG, barcode, isMeal, componentsJson, useCount, lastUsedAt, " +
                    "favorite) VALUES ('lib1', 1, 2, NULL, 'חומוס', '[]', 200.0, 330.0, 16.0, 28.0, 18.0, NULL, 0, " +
                    "NULL, 2, 5, 1)",
            )
            db.execSQL(
                "INSERT INTO water_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, " +
                    "logicalDay, ml) VALUES ('w1', 1, 2, NULL, 1794020400000, 420, '2026-11-07', 500)",
            )
        }
        helper.runMigrationsAndValidate(helperName, 3, true, MIGRATION_2_3).close()

        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), KalilDatabase::class.java, dbName)
            .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
            .allowMainThreadQueries()
            .build()
        val zone = ZoneId.of("Asia/Bangkok")
        val clock = Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), zone)
        val target = TestDb()
        try {
            val food = FoodRepository(room, DayClock(clock, room.profileDao()) { zone })
            // The 1.4 features on the migrated file: a latte (drink + linked food), the 1.3 meal edited and moved.
            food.logDrink(DrinkRequest("coffee_milk", 250, "Latte"))
            val e2 = food.get("e2")!!
            food.saveIfUnchanged(
                "e2",
                e2.entry.updatedAt,
                EntryEdit(e2.entry.mealSlot, e2.items.map { it.copy(grams = 150.0, kcal = 240.0) }),
            )
            food.move(listOf("e2"), CopyPlan.Target(LocalDate.of(2026, 11, 7)))
            assertThat(food.claudeMatch("e1").live).isNull() // a 1.3 import has no ref (B13)

            val source = BackupSerializer(room, clock, "1.4.0", "t417")
            val v2 = source.export()
            val snapshot = source.snapshot()
            val into = BackupSerializer(target.db, target.clock, "1.4.0", "t417b")
            into.restore(into.parse(v2), RestoreMode.REPLACE)
            val again = into.snapshot()
            assertThat(again.foodEntries.sortedBy { it.id }).isEqualTo(snapshot.foodEntries.sortedBy { it.id })
            assertThat(again.foodItems.sortedBy { it.id }).isEqualTo(snapshot.foodItems.sortedBy { it.id })
            assertThat(again.waterEntries.sortedBy { it.id }).isEqualTo(snapshot.waterEntries.sortedBy { it.id })
            assertThat(again.libraryFoods.sortedBy { it.id }).isEqualTo(snapshot.libraryFoods.sortedBy { it.id })
            assertThat(again.foodEntries).hasSize(4) // e1, e2, the tombstone e3, the latte's food
            assertThat(again.foodEntries.single { it.id == "e3" }.deletedAt).isEqualTo(7L) // tombstones travel (D-40)
            assertThat(again.foodEntries.single { it.id == "e2" }.logicalDay).isEqualTo("2026-11-07")
            assertThat(again.foodItems.single { it.id == "i2" }.kcal).isEqualTo(240.0)
            assertThat(again.waterEntries.map { it.drink }).containsExactly("water", "coffee_milk")
            assertThat(again.libraryFoods.single().favorite).isTrue()
        } finally {
            room.close()
            target.close()
        }
    }

    @Test
    fun `F45_E1 v3 to v4 - every real-shaped row and value survives, the new day_status columns at their defaults`() =
        runTest {
            helper.createDatabase(helperName, 3).use { db ->
                // As 1.6 writes them: a manual meal, a PENDING and a FAILED photo entry (≤ 1.2), a tombstone.
                db.execSQL(
                    "INSERT INTO food_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, logicalDay, " +
                        "mealSlot, source, photoPath, aiStatus, offSchedule, note, claudeRef, claudeFingerprint, " +
                        "copiedFromId, importedAt) VALUES " +
                        "('e1', 1, 2, NULL, 1000, 120, '2026-11-30', 'LUNCH', 'MANUAL', NULL, 'NONE', 0, 'הערה', " +
                        "NULL, NULL, NULL, NULL), " +
                        "('e2', 3, 4, NULL, 2000, 120, '2026-11-30', 'DINNER', 'PHOTO', 'photos/2026/11/e2.jpg', " +
                        "'PENDING', 0, NULL, NULL, NULL, NULL, NULL), " +
                        "('e3', 5, 6, NULL, 3000, 120, '2026-11-29', 'BREAKFAST', 'PHOTO', 'photos/2026/11/e3.jpg', " +
                        "'FAILED', 0, NULL, 'ex-abc123', 'fp1', NULL, 7), " +
                        "('e4', 8, 9, 10, 4000, 120, '2026-11-29', 'SNACK', 'CLAUDE', NULL, 'CONFIRMED', 1, NULL, " +
                        "NULL, NULL, 'e1', NULL)",
                )
                db.execSQL(
                    "INSERT INTO food_item (id, createdAt, updatedAt, deletedAt, entryId, name, grams, kcal, " +
                        "proteinG, carbsG, fatG, origin, aiConfidence, libraryFoodId, qty, unit, ml) VALUES " +
                        "('i1', 1, 2, NULL, 'e1', 'סלט', 200.0, 150.0, 3.0, 10.0, 9.0, 'MANUAL', NULL, NULL, " +
                        "1.0, 'PLATE', NULL)",
                )
                db.execSQL(
                    "INSERT INTO day_status (id, createdAt, updatedAt, deletedAt, logicalDay, markedComplete) VALUES " +
                        "('d1', 1, 2, NULL, '2026-11-28', 1), ('d2', 3, 4, NULL, '2026-11-29', 0), " +
                        "('d3', 5, 6, 7, '2026-11-27', 1)",
                )
                db.execSQL(
                    "INSERT INTO reminder_config (id, createdAt, updatedAt, deletedAt, type, enabled, scheduleJson, " +
                        "quietStartMin, quietEndMin) VALUES " +
                        "('r1', 1, 2, NULL, 'WATER', 1, '{\"everyMin\":90}', 1350, 420), " +
                        "('r2', 1, 2, NULL, 'MEAL', 0, '{}', 1350, 420)",
                )
            }
            helper.runMigrationsAndValidate(helperName, 4, true, MIGRATION_3_4).use { db ->
                db.query("SELECT id, markedComplete, deletedAt, state, skippedSlots FROM day_status ORDER BY id").use {
                    assertThat(it.count).isEqualTo(3)
                    val rows = buildList {
                        while (it.moveToNext()) {
                            add(
                                listOf(
                                    it.getString(0),
                                    it.getInt(1),
                                    if (it.isNull(2)) null else it.getLong(2),
                                    if (it.isNull(3)) null else it.getString(3),
                                    it.getString(4),
                                ),
                            )
                        }
                    }
                    assertThat(rows).containsExactly(
                        listOf("d1", 1, null, null, ""),
                        listOf("d2", 0, null, null, ""),
                        listOf("d3", 1, 7L, null, ""),
                    ).inOrder()
                }
            }

            val room = Room.databaseBuilder(
                ApplicationProvider.getApplicationContext(),
                KalilDatabase::class.java,
                dbName,
            ).apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }.allowMainThreadQueries().build()
            try {
                val e2 = room.foodEntryDao().get("e2")!!
                assertThat(e2.aiStatus).isEqualTo(app.kalil.core.model.AiStatus.PENDING)
                assertThat(e2.photoPath).isEqualTo("photos/2026/11/e2.jpg")
                val e3 = room.foodEntryDao().get("e3")!!
                assertThat(e3.aiStatus).isEqualTo(app.kalil.core.model.AiStatus.FAILED)
                assertThat(listOf(e3.claudeRef, e3.claudeFingerprint, e3.importedAt))
                    .containsExactly("ex-abc123", "fp1", 7L).inOrder()
                val e4 = room.foodEntryDao().get("e4")!!
                assertThat(listOf(e4.deletedAt, e4.copiedFromId)).containsExactly(10L, "e1").inOrder()
                assertThat(room.foodEntryDao().get("e1")!!.note).isEqualTo("הערה")
                val item = room.foodItemDao().forEntry("e1").single()
                assertThat(listOf(item.kcal, item.qty, item.unit)).containsExactly(150.0, 1.0, "PLATE").inOrder()
                val days = room.dayStatusDao().all().sortedBy { it.id }
                assertThat(days.map { it.markedComplete }).containsExactly(true, false, true).inOrder()
                assertThat(days.map { it.state }).containsExactly(null, null, null)
                assertThat(days.map { it.skippedSlots }).containsExactly("", "", "")
                assertThat(days.single { it.id == "d3" }.deletedAt).isEqualTo(7L)
                val reminders = room.reminderConfigDao().all().sortedBy { it.id }
                assertThat(reminders.map { it.type.name }).containsExactly("WATER", "MEAL").inOrder()
                assertThat(reminders.map { it.enabled }).containsExactly(true, false).inOrder()
                // A v3 row marked complete reads as COMPLETE (FR-E40) through the one reading.
                val d1 = days.first()
                val reading = app.kalil.core.day.DayState.of(
                    app.kalil.core.day.DayRowState(
                        d1.state,
                        app.kalil.core.day.SkippedSlots.decode(d1.skippedSlots),
                        d1.markedComplete,
                    ),
                    emptyList(),
                    emptyList(),
                    null,
                    0,
                )
                assertThat(reading.state).isEqualTo(app.kalil.core.day.DayStateKind.COMPLETE)
            } finally {
                room.close()
            }
        }

    @Test
    fun `F46_R2 v4 to v5 - every real-shaped v4 row and value survives, the module tables are empty`() = runTest {
        helper.createDatabase(helperName, 4).use { db ->
            // As 1.7 writes them: an ESTIMATE meal, a PENDING photo, a tombstone, day states, CLOSE_DAY, steps.
            db.execSQL(
                "INSERT INTO food_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, logicalDay, " +
                    "mealSlot, source, photoPath, aiStatus, offSchedule, note, claudeRef, claudeFingerprint, " +
                    "copiedFromId, importedAt) VALUES " +
                    "('e1', 1, 2, NULL, 1000, 120, '2026-12-01', 'LUNCH', 'ESTIMATE', NULL, 'NONE', 0, 'בערך', " +
                    "NULL, NULL, NULL, NULL), " +
                    "('e2', 3, 4, NULL, 2000, 120, '2026-12-01', 'DINNER', 'PHOTO', 'photos/2026/12/e2.jpg', " +
                    "'PENDING', 0, NULL, NULL, NULL, NULL, NULL), " +
                    "('e3', 5, 6, 7, 3000, 120, '2026-11-30', 'SNACK', 'CLAUDE', NULL, 'CONFIRMED', 1, NULL, " +
                    "'ex-1', 'fp', 'e1', 8)",
            )
            db.execSQL(
                "INSERT INTO day_status (id, createdAt, updatedAt, deletedAt, logicalDay, markedComplete, state, " +
                    "skippedSlots) VALUES ('d1', 1, 2, NULL, '2026-11-30', 1, 'COMPLETE', ''), " +
                    "('d2', 3, 4, NULL, '2026-12-01', 0, 'PARTIAL', 'BREAKFAST,SNACK'), " +
                    "('d3', 5, 6, NULL, '2026-11-29', 1, 'FASTED', ''), ('d4', 7, 8, 9, '2026-11-28', 0, NULL, '')",
            )
            db.execSQL(
                "INSERT INTO reminder_config (id, createdAt, updatedAt, deletedAt, type, enabled, scheduleJson, " +
                    "quietStartMin, quietEndMin) VALUES " +
                    "('r1', 1, 2, NULL, 'CLOSE_DAY', 1, '{\"minute\":1260}', 1350, 420)",
            )
            db.execSQL(
                "INSERT INTO step_day (id, createdAt, updatedAt, deletedAt, logicalDay, steps) VALUES " +
                    "('s1', 1, 2, NULL, '2026-12-01', 8123), ('s2', 3, 4, 5, '2026-11-30', 100)",
            )
        }
        helper.runMigrationsAndValidate(helperName, 5, true, MIGRATION_4_5).use { db ->
            MED_TABLES.forEach { table ->
                db.query("SELECT COUNT(*) FROM $table").use {
                    it.moveToFirst()
                    assertThat(it.getInt(0)).isEqualTo(0)
                }
            }
            db.query("SELECT id, steps, deletedAt, walkMinutes FROM step_day ORDER BY id").use {
                val rows = buildList {
                    while (it.moveToNext()) {
                        add(
                            listOf(
                                it.getString(0),
                                it.getInt(1),
                                if (it.isNull(2)) null else it.getLong(2),
                                if (it.isNull(3)) null else it.getInt(3),
                            ),
                        )
                    }
                }
                assertThat(rows).containsExactly(listOf("s1", 8123, null, null), listOf("s2", 100, 5L, null)).inOrder()
            }
        }
        val room = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            KalilDatabase::class.java,
            dbName,
        ).apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }.allowMainThreadQueries().build()
        try {
            val entries = room.foodEntryDao().all().sortedBy { it.id }
            assertThat(entries.map { it.source.name }).containsExactly("ESTIMATE", "PHOTO", "CLAUDE").inOrder()
            assertThat(entries.map { it.aiStatus.name }).containsExactly("NONE", "PENDING", "CONFIRMED").inOrder()
            assertThat(entries.map { it.deletedAt }).containsExactly(null, null, 7L).inOrder()
            assertThat(entries[0].note).isEqualTo("בערך")
            assertThat(entries[1].photoPath).isEqualTo("photos/2026/12/e2.jpg")
            assertThat(listOf(entries[2].claudeRef, entries[2].copiedFromId, entries[2].importedAt))
                .containsExactly("ex-1", "e1", 8L).inOrder()
            val days = room.dayStatusDao().all().sortedBy { it.id }
            assertThat(days.map { it.state?.name }).containsExactly("COMPLETE", "PARTIAL", "FASTED", null).inOrder()
            assertThat(days.map { it.skippedSlots }).containsExactly("", "BREAKFAST,SNACK", "", "").inOrder()
            assertThat(days.map { it.markedComplete }).containsExactly(true, false, true, false).inOrder()
            assertThat(days.last().deletedAt).isEqualTo(9L)
            val reminder = room.reminderConfigDao().all().single()
            assertThat(listOf(reminder.type.name, reminder.scheduleJson, reminder.quietStartMin))
                .containsExactly("CLOSE_DAY", "{\"minute\":1260}", 1350).inOrder()
            val steps = room.stepDayDao().all().sortedBy { it.id }
            assertThat(steps.map { it.steps }).containsExactly(8123, 100).inOrder()
            assertThat(steps.map { it.walkMinutes }).containsExactly(null, null)
            assertThat(room.medSettingsDao().get()).isNull() // absent row = the module is off (FR-RX01)
            assertThat(room.medicationDao().all()).isEmpty()
        } finally {
            room.close()
        }
    }

    @Test
    fun `F62_R2 v5 to v6 - every real-shaped v5 row survives, the change journal is new and empty`() = runTest {
        helper.createDatabase(helperName, 5).use { db ->
            db.execSQL(
                "INSERT INTO food_entry (id, createdAt, updatedAt, deletedAt, loggedAt, tzOffsetMin, logicalDay, " +
                    "mealSlot, source, photoPath, aiStatus, offSchedule, note, claudeRef, claudeFingerprint, " +
                    "copiedFromId, importedAt) VALUES " +
                    "('e1', 1, 2, NULL, 1000, 120, '2026-12-01', 'LUNCH', 'ESTIMATE', NULL, 'NONE', 0, 'בערך', " +
                    "NULL, NULL, NULL, NULL), " +
                    "('e3', 5, 6, 7, 3000, 120, '2026-11-30', 'SNACK', 'CLAUDE', NULL, 'CONFIRMED', 1, NULL, " +
                    "'ex-1', 'fp', 'e1', 8)",
            )
            db.execSQL(
                "INSERT INTO food_item (id, createdAt, updatedAt, deletedAt, entryId, name, grams, kcal, proteinG, " +
                    "carbsG, fatG, origin, aiConfidence, libraryFoodId, qty, unit, ml) VALUES " +
                    "('i1', 1, 2, NULL, 'e1', 'שקשוקה', 300.0, 330.0, 18.0, 14.0, 22.0, 'AI', 0.7, NULL, 1.0, " +
                    "'serving', NULL)",
            )
            db.execSQL(
                "INSERT INTO day_status (id, createdAt, updatedAt, deletedAt, logicalDay, markedComplete, state, " +
                    "skippedSlots) VALUES ('d2', 3, 4, NULL, '2026-12-01', 0, 'PARTIAL', 'BREAKFAST,SNACK')",
            )
            db.execSQL(
                "INSERT INTO med_dose (id, createdAt, updatedAt, deletedAt, medicationId, logicalDay, dueAt, " +
                    "takenAt, status, doseText, site, note) VALUES ('dose-m-1', 1, 2, NULL, 'm', '2026-12-01', " +
                    "10, 11, 'TAKEN', '1 unit', NULL, NULL)",
            )
            db.execSQL(
                "INSERT INTO step_day (id, createdAt, updatedAt, deletedAt, logicalDay, steps, walkMinutes) VALUES " +
                    "('s1', 1, 2, NULL, '2026-12-01', 8123, 31)",
            )
        }
        helper.runMigrationsAndValidate(helperName, 6, true, MIGRATION_5_6).use { db ->
            db.query("SELECT COUNT(*) FROM change_journal").use {
                it.moveToFirst()
                assertThat(it.getInt(0)).isEqualTo(0)
            }
        }
        val room = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            KalilDatabase::class.java,
            dbName,
        ).apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }.allowMainThreadQueries().build()
        try {
            val entries = room.foodEntryDao().all().sortedBy { it.id }
            assertThat(entries.map { it.id to it.deletedAt }).containsExactly("e1" to null, "e3" to 7L).inOrder()
            assertThat(entries[0].note).isEqualTo("בערך")
            assertThat(listOf(entries[1].claudeRef, entries[1].copiedFromId, entries[1].importedAt))
                .containsExactly("ex-1", "e1", 8L).inOrder()
            val item = room.foodItemDao().all().single()
            assertThat(listOf(item.name, item.kcal, item.qty, item.unit))
                .containsExactly("שקשוקה", 330.0, 1.0, "serving")
                .inOrder()
            val day = room.dayStatusDao().all().single()
            assertThat(listOf(day.state?.name, day.skippedSlots))
                .containsExactly("PARTIAL", "BREAKFAST,SNACK").inOrder()
            assertThat(room.medDoseDao().all().single().doseText).isEqualTo("1 unit")
            assertThat(room.stepDayDao().all().single().walkMinutes).isEqualTo(31)
            assertThat(room.changeJournalDao().count()).isEqualTo(0)
        } finally {
            room.close()
        }
    }

    @Test
    fun `T602 MIGRATION_5_6 only creates - and no journal column is named updatedAt (A-22)`() {
        val creates = listOf("CREATE TABLE IF NOT EXISTS", "CREATE INDEX IF NOT EXISTS")
        assertThat(V6_TABLES.all { sql -> creates.any { sql.startsWith(it) } })
            .isTrue()
        assertThat(V6_TABLES.first()).doesNotContain("`updatedAt`")
        val json = File("schemas/${KalilDatabase::class.java.name}/6.json").readText()
        val journal = json.substringAfter("\"tableName\": \"change_journal\"").substringBefore("\"primaryKey\"")
        assertThat(journal).doesNotContain("\"columnName\": \"updatedAt\"")
        assertThat(journal).contains("\"columnName\": \"madeDay\"")
        assertThat(journal).contains("\"columnName\": \"role\"")
    }

    @Test
    fun v3_schemaIsFrozen_releasedSchemaJsonNeverChanges() {
        // G5 / D-58: once a schema-3 build left the branch, 3.json is frozen — any change = a 3 → 4 migration.
        // FROZEN_V3_SHA256 is set when the first schema-3 build is released (T419); until then only the identity
        // hash of the exported file is checked against itself to keep the test meaningful.
        val json = File("schemas/${KalilDatabase::class.java.name}/3.json").readText()
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertThat(hash).isEqualTo(FROZEN_V3_SHA256)
        assertThat(V3_COLUMNS.map { it.first }.toSet())
            .containsExactly("food_entry", "food_item", "library_food", "water_entry", "fast_log", "weekly_summary")
    }

    @Test
    fun v4_schemaIsFrozen_releasedSchemaJsonNeverChanges() {
        // D-58 / T555: v1.7.0 releases schema 4; any later change is a 4 → 5 migration, never an edit of 4.json.
        val json = File("schemas/${KalilDatabase::class.java.name}/4.json").readText()
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertThat(hash).isEqualTo(FROZEN_V4_SHA256)
    }

    @Test
    fun v5_schemaIsFrozen_releasedSchemaJsonNeverChanges() {
        // D-58 / T575: v1.8.0 releases schema 5; any later change is a 5 → 6 migration, never an edit of 5.json.
        val json = File("schemas/${KalilDatabase::class.java.name}/5.json").readText()
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertThat(hash).isEqualTo(FROZEN_V5_SHA256)
    }

    @Test
    fun v6_schemaIsFrozen_releasedSchemaJsonNeverChanges() {
        // D-58 / T614: v1.9.0 releases schema 6; any later change is a 6 → 7 migration, never an edit of 6.json.
        val json = File("schemas/${KalilDatabase::class.java.name}/6.json").readText()
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertThat(hash).isEqualTo(FROZEN_V6_SHA256)
    }

    @Test
    fun `F90 E2 schema 6 frozen in 1_9_6`() {
        // 015 changed no table (1.9.6 = schema 6, as frozen). on purpose (016 T721): the "still 6, no 7.json, backup 4"
        // half moved to F97_G1 below — 1.9.7 adds schema 7 and backup format 5 by design (FR-MA120, FR-MA121).
        v6_schemaIsFrozen_releasedSchemaJsonNeverChanges()
    }

    @Test
    fun `F97_G1 v6 to v7 - every module row survives, the new columns hold their defaults (FR-MA120)`() = runTest {
        helper.createDatabase(helperName, 6).use { db ->
            db.execSQL(
                "INSERT INTO med_settings (id, createdAt, updatedAt, deletedAt, enabled, enabledAt, introSeenAt, " +
                    "lastSummaryTo, summaryOffers, offRangesJson) VALUES ('med', 1, 2, NULL, 1, 1, 1, NULL, 'week4', " +
                    "'[{\"from\":5,\"to\":9}]')",
            )
            listOf("m1" to "WEEKLY", "m2" to "DAILY").forEachIndexed { i, (id, schedule) ->
                db.execSQL(
                    "INSERT INTO medication (id, createdAt, updatedAt, deletedAt, name, form, schedule, weekday, " +
                        "timeMin, doseText, doseChangesJson, instructions, leafletUrl, startDay, endedDay, sitesOff, " +
                        "reminderOn, notifSlot, sortOrder) VALUES ('$id', 1, 2, NULL, 'Testmed$i', 'INJECTION', " +
                        "'$schedule', 4, 600, '2.5 mg', '[]', 'call the clinic', NULL, '2026-11-01', NULL, " +
                        "'ARM_L,ARM_R', 1, $i, $i)",
                )
            }
            (1..10).forEach { n ->
                db.execSQL(
                    "INSERT INTO med_dose (id, createdAt, updatedAt, deletedAt, medicationId, logicalDay, dueAt, " +
                        "takenAt, status, doseText, site, note) VALUES ('dose-m1-$n', 1, 2, NULL, 'm1', " +
                        "'2026-11-0$n', $n, ${n + 1}, 'TAKEN', '2.5 mg', 'THIGH_R', NULL)",
                )
            }
            db.execSQL(
                "INSERT INTO med_side_effect (id, createdAt, updatedAt, deletedAt, logicalDay, loggedAt, symptom, " +
                    "severity, note) VALUES ('se-2026-11-02-NAUSEA', 1, 2, NULL, '2026-11-02', 3, 'NAUSEA', 'MILD', " +
                    "NULL)",
            )
            db.execSQL(
                "INSERT INTO med_task (id, createdAt, updatedAt, deletedAt, kind, title, dueDay, remindDaysBefore, " +
                    "remindAtMin, repeatMonths, doneAt, note) VALUES ('t1', 1, 2, NULL, 'BLOOD_TEST', NULL, " +
                    "'2026-12-20', 1, 540, 3, NULL, NULL)",
            )
        }
        helper.runMigrationsAndValidate(helperName, 7, true, MIGRATION_6_7).close()
        val room = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            KalilDatabase::class.java,
            dbName,
        ).apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }.allowMainThreadQueries().build()
        try {
            val meds = room.medicationDao().all().sortedBy { it.id }
            assertThat(meds.map { it.name }).containsExactly("Testmed0", "Testmed1").inOrder()
            meds.forEach { m ->
                assertThat(listOf(m.doseText, m.instructions, m.sitesOff, m.startDay))
                    .containsExactly("2.5 mg", "call the clinic", "ARM_L,ARM_R", "2026-11-01").inOrder()
                assertThat(listOf(m.ingredient, m.doseMg, m.supplyPerPack, m.supplyCount, m.supplySetAt))
                    .containsExactly(null, null, null, null, null)
                assertThat(m.eveOn).isTrue()
                assertThat(m.eveMin).isEqualTo(1200)
            }
            val doses = room.medDoseDao().all()
            assertThat(doses).hasSize(10)
            assertThat(doses.map { it.site?.name }.toSet()).containsExactly("THIGH_R")
            assertThat(doses.all { it.doseMg == null && it.doseText == "2.5 mg" }).isTrue()
            assertThat(room.medSideEffectDao().all().single().id).isEqualTo("se-2026-11-02-NAUSEA")
            assertThat(room.medTaskDao().all().single().repeatMonths).isEqualTo(3)
            assertThat(room.medSettingsDao().all().single().summaryOffers).isEqualTo("week4")
            assertThat(room.medHungerDao().all()).isEmpty()
        } finally {
            room.close()
        }
    }

    @Test
    fun `T721 MIGRATION_6_7 only adds - no rewrite, no drop (FR-MA120)`() {
        assertThat(V7_COLUMNS.all { (_, def) -> def.contains("NOT NULL").not() || def.contains("DEFAULT") }).isTrue()
        val creates = listOf("CREATE TABLE IF NOT EXISTS", "CREATE INDEX IF NOT EXISTS")
        assertThat(V7_TABLES.all { sql -> creates.any { sql.startsWith(it) } }).isTrue()
        assertThat(V7_COLUMNS.map { it.first }.toSet()).containsExactly("medication", "med_dose")
        assertThat(KalilDatabase.VERSION).isEqualTo(7)
    }

    @Test
    fun v7_schemaIsFrozen_releasedSchemaJsonNeverChanges() {
        // D-58 / T721: v1.9.7 releases schema 7; any later change is a 7 → 8 migration, never an edit of 7.json.
        val json = File("schemas/${KalilDatabase::class.java.name}/7.json").readText()
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertThat(hash).isEqualTo(FROZEN_V7_SHA256)
    }

    private companion object {
        val MED_TABLES = listOf("med_settings", "medication", "med_dose", "med_side_effect", "med_task")

        /** Set at T419, v1.4.0 (D-58): schema 3 left the branch; any change is a 3→4 migration, never an edit. */
        const val FROZEN_V3_SHA256 = "7c0a7baeafac9ba370cc975a32cc6ece38a1a9cc5dc2573b46c3869cabdfda05"

        /** Set at T555, v1.7.0 (D-58, D-72): schema 4 left the branch; any change is a 4→5 migration, never an edit. */
        const val FROZEN_V4_SHA256 = "d234f33d05ae933d7902fc490b6f58ec72e17b926603573f2b080acb8791ea4e"

        /** Set at T575, v1.8.0 (D-58, D-81): schema 5 left the branch; any change is a 5→6 migration, never an edit. */
        const val FROZEN_V5_SHA256 = "9e9af5405693bb8ce4e945a815ccf89443fe4892c3beb8dc45e5c4d5797d5159"

        /** Set at T614, v1.9.0 (D-58, D-88): schema 6 left the branch; any change is a 6→7 migration, never an edit. */
        const val FROZEN_V6_SHA256 = "88460a1b68b7161f467388d312eae99977ae64911b25a915e44293c4de2f90bc"

        /** Set at T721, v1.9.7 (D-58, FR-MA120): schema 7 leaves the branch; any change is a 7→8 migration. */
        const val FROZEN_V7_SHA256 = "f80c7935fced2dd9e23439e255c7fd81ffd491ec2c990f3976ab3d94631c5430"
    }
}
