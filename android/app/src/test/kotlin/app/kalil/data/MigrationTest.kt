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
}
