package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T419 fixes A, D4-02 (backup-format "Tests (required)"): unknown enum values restore as their defaults. */
@RunWith(AndroidJUnit4::class)
class T419BackupEnumTest {
    private val source = TestDb()
    private val target = TestDb()

    @After fun close() {
        source.close()
        target.close()
    }

    private fun serializer(t: TestDb) = BackupSerializer(t.db, t.clock, appVersion = "1.9.0", deviceId = "device-9")

    /** [row] of table [table] in [data] with [field] set to [value] (every row of that table). */
    private fun JsonObject.with(table: String, field: String, value: String): JsonObject = JsonObject(
        this + (
            table to JsonArray(
                (getValue(table) as JsonArray).map { JsonObject(it.jsonObject + (field to JsonPrimitive(value))) },
            )
        ),
    )

    @Test
    fun `D4-02 unknown enum restores as default - a newer FoodSource, meal slot and drink code never fail it`() =
        runTest {
            BackupSeed.seed(source.db)
            val root = Json.parseToJsonElement(serializer(source).export()).jsonObject
            val data = root.getValue("data").jsonObject
                .with("foodEntries", "source", "VOICE")
                .with("foodEntries", "mealSlot", "BRUNCH")
                .with("waterEntries", "drink", "kombucha")
            val newer: JsonElement = JsonObject(
                root + ("data" to data) + ("checksum" to JsonPrimitive(BackupSerializer.checksum(data))),
            )
            val parsed = serializer(target).parse(newer.toString()) // never INVALID_DATA
            serializer(target).restore(parsed, RestoreMode.REPLACE)

            val entries = target.db.foodEntryDao().all()
            assertThat(entries).isNotEmpty()
            assertThat(entries.map { it.source }.toSet()).containsExactly(FoodSource.TEXT)
            assertThat(entries.map { it.mealSlot }.toSet()).containsExactly(MealSlot.OTHER)
            assertThat(target.db.waterEntryDao().all().map { it.drink }.toSet()).containsExactly("other")
            // Everything else came back as written.
            assertThat(target.db.foodItemDao().all().map { it.id }.toSet())
                .isEqualTo(source.db.foodItemDao().all().map { it.id }.toSet())
        }

    @Test
    fun `D4-02 known values pass through untouched`() = runTest {
        BackupSeed.seed(source.db)
        val parsed = serializer(target).parse(serializer(source).export())
        assertThat(parsed.data.foodEntries.map { it.source }.toSet())
            .isEqualTo(source.db.foodEntryDao().all().map { it.source }.toSet())
        assertThat(parsed.data.waterEntries.map { it.drink }).containsExactly("water")
    }
}
