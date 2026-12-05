package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayRowState
import app.kalil.core.day.DayState
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.SkippedSlots
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.data.TestDb
import app.kalil.data.entity.DayStatusEntity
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
import java.io.File

/** 008 T541b (FR-E44, A-10, plan §2.5): backup format 3 — day states, skips, estimates and CLOSE_DAY travel. */
@RunWith(AndroidJUnit4::class)
class F45BackupFormat3Test {
    private val source = TestDb()
    private val target = TestDb()

    @After fun close() {
        source.close()
        target.close()
    }

    private fun serializer(t: TestDb) = BackupSerializer(t.db, t.clock, appVersion = "1.7.0", deviceId = "device-8")

    private fun fixture(n: Int) = File("src/test/resources/fixtures/backup-v$n.json").readText()

    /** [text] with its data rewritten by [edit] and the checksum recomputed (a file a later Kalil wrote). */
    private fun rewrite(
        text: String,
        format: Int? = null,
        schema: Int? = null,
        edit: (JsonObject) -> JsonObject,
    ): String {
        val root = Json.parseToJsonElement(text).jsonObject
        val data = edit(root.getValue("data").jsonObject)
        var out = root + ("data" to data) + ("checksum" to JsonPrimitive(BackupSerializer.checksum(data)))
        format?.let { out = out + ("formatVersion" to JsonPrimitive(it)) }
        schema?.let { out = out + ("schemaVersion" to JsonPrimitive(it)) }
        return JsonObject(out).toString()
    }

    private fun JsonObject.addRow(table: String, row: JsonObject) =
        JsonObject(this + (table to JsonArray((getValue(table) as JsonArray) + row)))

    @Test
    fun `F45_G3 v1, v2 and v3 fixtures restore - v2 to v3 fills state null and skippedSlots empty`() = runTest {
        for (n in 1..3) {
            TestDb().let { db ->
                try {
                    val s = BackupSerializer(db.db, db.clock, "t", "t")
                    val parsed = s.parse(fixture(n))
                    assertThat(parsed.meta.formatVersion).isEqualTo(n)
                    s.restore(parsed, RestoreMode.REPLACE)
                    assertThat(db.db.dayStatusDao().all()).isNotEmpty()
                } finally {
                    db.close()
                }
            }
        }
        val s = serializer(target)
        s.restore(s.parse(fixture(2)), RestoreMode.REPLACE)
        val d1 = target.db.dayStatusDao().all().single()
        assertThat(listOf(d1.markedComplete, d1.state, d1.skippedSlots)).containsExactly(true, null, "").inOrder()
    }

    @Test
    fun `F45_G3 the v3 fixture restores its day states, skips, estimate, pending photo and CLOSE_DAY row`() = runTest {
        val s = serializer(target)
        val parsed = s.parse(fixture(3))
        assertThat(parsed.meta.formatVersion).isEqualTo(3)
        assertThat(parsed.meta.schemaVersion).isEqualTo(4)
        s.restore(parsed, RestoreMode.REPLACE)
        val days = target.db.dayStatusDao().all().associateBy { it.logicalDay }
        assertThat(days.getValue("2026-11-08").state).isEqualTo(DayStateKind.PARTIAL)
        assertThat(SkippedSlots.decode(days.getValue("2026-11-08").skippedSlots))
            .containsExactly(MealSlot.BREAKFAST, MealSlot.SNACK)
        assertThat(days.getValue("2026-11-09").state).isEqualTo(DayStateKind.FASTED)
        assertThat(days.getValue("2026-11-09").markedComplete).isTrue()
        assertThat(target.db.foodEntryDao().get("e3")!!.source).isEqualTo(FoodSource.ESTIMATE)
        val pending = target.db.foodEntryDao().get("e4")!!
        assertThat(pending.aiStatus).isEqualTo(app.kalil.core.model.AiStatus.PENDING)
        assertThat(pending.claudeRef).isEqualTo("photo-k7q2xz")
        assertThat(target.db.reminderConfigDao().all().map { it.type })
            .containsExactly(ReminderType.WATER, ReminderType.CLOSE_DAY)
    }

    @Test
    fun `F45_B3 a newer format or schema is refused, an unknown reminder type row is dropped, not a second WATER`() =
        runTest {
            BackupSeed.seed(source.db)
            BackupSeed.seedV3(source.db)
            val v3 = serializer(source).export()
            val s = serializer(target)
            val newer = rewrite(v3, format = FormatConverters.CURRENT + 1) { it }
            val format4 = runCatching { s.parse(newer) }.exceptionOrNull() as BackupException
            assertThat(format4.reason).isEqualTo(BackupException.Reason.NEWER_FORMAT)
            val newerSchema = rewrite(v3, schema = BackupSerializer.BACKUP_SCHEMA + 1) { it } // 011 A-7
            val schema5 = runCatching { s.parse(newerSchema) }.exceptionOrNull() as BackupException
            assertThat(schema5.reason).isEqualTo(BackupException.Reason.NEWER_FORMAT)

            val future = rewrite(v3) { data ->
                val row = (data.getValue("reminderConfigs") as JsonArray).first().jsonObject
                data.addRow(
                    "reminderConfigs",
                    JsonObject(row + ("id" to JsonPrimitive("r9")) + ("type" to JsonPrimitive("FUTURE"))),
                )
            }
            s.restore(s.parse(future), RestoreMode.REPLACE)
            val types = target.db.reminderConfigDao().all().map { it.type }
            assertThat(types).containsExactly(ReminderType.WATER, ReminderType.CLOSE_DAY)
            assertThat(target.db.reminderConfigDao().all().map { it.id }).doesNotContain("r9")
        }

    @Test
    fun `F45_B3 A-10 an unknown day state restores as no state and is not counted - an unknown skip name is dropped`() =
        runTest {
            BackupSeed.seed(source.db)
            BackupSeed.seedV3(source.db)
            val v3 = serializer(source).export()
            val future = rewrite(v3) { data ->
                val row = (data.getValue("dayStatuses") as JsonArray).first().jsonObject
                data.addRow(
                    "dayStatuses",
                    JsonObject(
                        row + mapOf(
                            "id" to JsonPrimitive("d9"),
                            "logicalDay" to JsonPrimitive("2026-11-10"),
                            "markedComplete" to JsonPrimitive(false),
                            "state" to JsonPrimitive("FUTURE"),
                            "skippedSlots" to JsonPrimitive("BRUNCH,LUNCH"),
                        ),
                    ),
                )
            }
            val s = serializer(target)
            s.restore(s.parse(future), RestoreMode.REPLACE)
            val d9 = target.db.dayStatusDao().all().single { it.id == "d9" }
            assertThat(d9.state).isNull()
            val reading = DayState.of(
                DayRowState(d9.state, SkippedSlots.decode(d9.skippedSlots), d9.markedComplete),
                emptyList(),
                emptyList(),
                null,
                0,
            )
            assertThat(reading.state).isNull() // not COMPLETE: the target never counts it
            assertThat(reading.skipped).containsExactly(MealSlot.LUNCH)
        }

    @Test
    fun `F45_M1 merge on logicalDay - local newer keeps local, backup newer brings its state and skips together`() =
        runTest {
            val day = "2026-11-20"
            source.db.dayStatusDao().upsert(
                DayStatusEntity("src", 1, 100, null, day, false, DayStateKind.PARTIAL, "LUNCH"),
            )
            val backup = serializer(source).export()
            // Local is newer → local kept, one row.
            target.db.dayStatusDao().upsert(DayStatusEntity("loc", 1, 200, null, day, true, DayStateKind.COMPLETE, ""))
            val s = serializer(target)
            s.restore(s.parse(backup), RestoreMode.MERGE)
            val kept = target.db.dayStatusDao().all().single()
            assertThat(listOf(kept.id, kept.state, kept.skippedSlots))
                .containsExactly("loc", DayStateKind.COMPLETE, "").inOrder()
            // Backup newer → its state and skips win, in the local row's id (natural key).
            target.db.dayStatusDao().upsert(kept.copy(updatedAt = 50))
            s.restore(s.parse(backup), RestoreMode.MERGE)
            val won = target.db.dayStatusDao().all().single()
            assertThat(listOf(won.id, won.state, won.skippedSlots, won.markedComplete))
                .containsExactly("loc", DayStateKind.PARTIAL, "LUNCH", false).inOrder()
        }

    @Test
    fun `F45_R1 Replace and Merge round trips of a v3 backup keep every row, and a v3 export is byte-stable`() =
        runTest {
            BackupSeed.seed(source.db)
            BackupSeed.seedV3(source.db)
            val first = serializer(source).export()
            val original = serializer(source).snapshot()
            val s = serializer(target)
            s.restore(s.parse(first), RestoreMode.REPLACE)
            assertThat(s.snapshot()).isEqualTo(original)
            assertThat(s.export()).isEqualTo(first) // byte-stable
            s.restore(s.parse(first), RestoreMode.MERGE) // merging the same file changes nothing
            assertThat(s.snapshot()).isEqualTo(original)
            val parsedAgain: JsonElement = Json.parseToJsonElement(s.export())
            assertThat(parsedAgain.jsonObject.getValue("formatVersion"))
                .isEqualTo(JsonPrimitive(FormatConverters.CURRENT))
        }
}
