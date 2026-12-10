package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 009 T561b (FR-RX50, RX51, RX52; A-1, A-6; plan §2): backup format 4 — the medication module travels in FULL files,
 * never in a REPO snapshot, and a Replace never wipes module data a file doesn't carry. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class F46BackupFormat4Test {
    private val source = TestDb()
    private val target = TestDb()

    @After fun close() {
        source.close()
        target.close()
    }

    private fun serializer(t: TestDb) = BackupSerializer(t.db, t.clock, appVersion = "1.8.0", deviceId = "device-9")

    private fun fixture(n: Int) = File("src/test/resources/fixtures/backup-v$n.json").readText()

    private suspend fun moduleRows(t: TestDb) = with(t.db) {
        listOf(
            medSettingsDao().all(),
            medicationDao().all(),
            medDoseDao().all(),
            medSideEffectDao().all(),
            medTasksOf(this),
        ).flatten().sortedBy { it.id }
    }

    private suspend fun medTasksOf(db: app.kalil.data.KalilDatabase) = db.medTaskDao().all()

    /** [text] with its data rewritten by [edit] and the checksum recomputed. */
    private fun rewrite(text: String, edit: (JsonObject) -> JsonObject): String {
        val root = Json.parseToJsonElement(text).jsonObject
        val data = edit(root.getValue("data").jsonObject)
        return JsonObject(root + ("data" to data) + ("checksum" to JsonPrimitive(BackupSerializer.checksum(data))))
            .toString()
    }

    @Test
    fun `F46_R1 v1, v2 and v3 fixtures restore with the module untouched - Replace keeps the phone's module rows`() =
        runTest {
            for (n in 1..3) {
                TestDb().let { t ->
                    try {
                        BackupSeed.seedV4(t.db)
                        val before = moduleRows(t)
                        val s = serializer(t)
                        val parsed = s.parse(fixture(n))
                        assertThat(parsed.meta.carriesModule).isFalse()
                        s.restore(parsed, RestoreMode.REPLACE)
                        assertThat(moduleRows(t)).isEqualTo(before) // A-1 (a)
                        assertThat(t.db.profileDao().get()).isNotNull()
                        assertThat(s.parse(fixture(n)).data.medications).isEmpty()
                    } finally {
                        t.close()
                    }
                }
            }
        }

    @Test
    fun `F46_R1 the v4 fixture restores every module row and walking minutes`() = runTest {
        val s = serializer(target)
        val parsed = s.parse(fixture(4))
        assertThat(parsed.meta.formatVersion).isEqualTo(4)
        assertThat(parsed.meta.carriesModule).isTrue()
        s.restore(parsed, RestoreMode.REPLACE)
        val settings = target.db.medSettingsDao().get()!!
        assertThat(settings.enabled).isTrue()
        assertThat(settings.offRangesJson).contains("from")
        val meds = target.db.medicationDao().all().sortedBy { it.id }
        assertThat(meds.map { it.name }).containsExactly("תרופה לדוגמה", "Example pill").inOrder()
        assertThat(meds.map { it.form }).containsExactly(MedForm.INJECTION, MedForm.PILL).inOrder()
        assertThat(meds[1].endedDay).isEqualTo("2026-11-20")
        val doses = target.db.medDoseDao().all().sortedBy { it.id }
        assertThat(doses.map { it.status })
            .containsExactly(DoseStatus.TAKEN, DoseStatus.SKIPPED, DoseStatus.TAKEN).inOrder()
        assertThat(doses.last().deletedAt).isNotNull()
        assertThat(target.db.medSideEffectDao().all().map { it.severity }).contains(Severity.SEVERE)
        assertThat(target.db.medTaskDao().all()).hasSize(2)
        assertThat(target.db.stepDayDao().all().single { it.id == "s-v4" }.walkMinutes).isEqualTo(34)
    }

    @Test
    fun `F46_R1 Replace and Merge round trips of a v4 backup keep every row, and a v4 export is byte-stable`() =
        runTest {
            BackupSeed.seed(source.db)
            BackupSeed.seedV3(source.db)
            BackupSeed.seedV4(source.db)
            val first = serializer(source).export()
            val original = serializer(source).snapshot()
            val s = serializer(target)
            s.restore(s.parse(first), RestoreMode.REPLACE)
            assertThat(s.snapshot()).isEqualTo(original)
            assertThat(s.export()).isEqualTo(first) // byte-stable
            s.restore(s.parse(first), RestoreMode.MERGE)
            assertThat(s.snapshot()).isEqualTo(original)
            // on purpose (016 T722): v5
            assertThat(Json.parseToJsonElement(first).jsonObject.getValue("formatVersion")).isEqualTo(JsonPrimitive(5))
        }

    @Test
    fun `F46_B3 A-1 a Replace from a REPO snapshot or a FULL file without medSettings keeps every module row`() =
        runTest {
            BackupSeed.seed(source.db)
            BackupSeed.seedV4(source.db)
            val repo = serializer(source).export(serializer(source).snapshot(), BackupScope.REPO)
            BackupSeed.seed(target.db)
            BackupSeed.seedV4(target.db)
            target.db.medicationDao().upsert(
                target.db.medicationDao().get("med1")!!.copy(name = "תרופה לדוגמה ב", updatedAt = 9L),
            )
            val before = moduleRows(target)
            val s = serializer(target)
            val parsedRepo = s.parse(repo)
            assertThat(parsedRepo.meta.scope).isEqualTo(BackupMeta.SCOPE_REPO)
            assertThat(parsedRepo.meta.carriesModule).isFalse()
            s.restore(parsedRepo, RestoreMode.REPLACE) // (b)
            assertThat(moduleRows(target)).isEqualTo(before)

            // (c) a FULL v4 file from a phone that never turned the module on.
            val never = TestDb()
            try {
                BackupSeed.seed(never.db)
                val full = serializer(never).export()
                val parsedFull = s.parse(full)
                assertThat(parsedFull.meta.carriesModule).isFalse()
                s.restore(parsedFull, RestoreMode.REPLACE)
                assertThat(moduleRows(target)).isEqualTo(before)
            } finally {
                never.close()
            }
        }

    @Test
    fun `F46_E1 A-1 d a Replace with a FULL v4 file carrying the module makes the module tables equal the file`() =
        runTest {
            BackupSeed.seedV4(source.db)
            source.db.medDoseDao().upsert(
                source.db.medDoseDao().get("dose-med1-2026-11-05")!!.copy(id = "dose-med1-2026-11-19"),
            )
            val file = serializer(source).export()
            // The target has a module row the file doesn't, with the module off.
            target.db.medSettingsDao().upsert(
                app.kalil.data.entity.MedSettingsEntity(createdAt = 1, updatedAt = 2, enabled = false),
            )
            target.db.medTaskDao().upsert(
                app.kalil.data.entity.MedTaskEntity("only-here", 1, 2, kind = app.kalil.core.med.MedTaskKind.OTHER),
            )
            val s = serializer(target)
            s.restore(s.parse(file), RestoreMode.REPLACE)
            assertThat(moduleRows(target)).isEqualTo(moduleRows(source))
            assertThat(target.db.medSettingsDao().get()!!.enabled).isTrue() // the file's med_settings decides
        }

    @Test
    fun `F46_M2 a Merge keeps the newer med_settings - the phone's newer off stays off, the rows arrive hidden`() =
        runTest {
            BackupSeed.seedV4(source.db)
            val file = serializer(source).export()
            target.db.medSettingsDao().upsert(
                app.kalil.data.entity.MedSettingsEntity(createdAt = 1, updatedAt = Long.MAX_VALUE / 2, enabled = false),
            )
            val s = serializer(target)
            s.restore(s.parse(file), RestoreMode.MERGE)
            assertThat(target.db.medSettingsDao().get()!!.enabled).isFalse()
            assertThat(target.db.medicationDao().all()).hasSize(2)
            assertThat(target.db.medDoseDao().all()).hasSize(3)
        }

    @Test
    fun `F46_G2 a REPO file has none of the module keys, says scope repo, and its checksum covers the stripped data`() =
        runTest {
            BackupSeed.seed(source.db)
            BackupSeed.seedV4(source.db)
            val repo = serializer(source).export(serializer(source).snapshot(), BackupScope.REPO)
            val root = Json.parseToJsonElement(repo).jsonObject
            val data = root.getValue("data").jsonObject
            BackupData.MODULE_KEYS.forEach { assertThat(data).doesNotContainKey(it) }
            assertThat(root.getValue("scope").jsonPrimitive.content).isEqualTo("repo")
            assertThat(repo).doesNotContain("תרופה לדוגמה")
            assertThat(repo).doesNotContain("Example pill")
            assertThat(repo).doesNotContain("כפי שנרשם")
            // walkMinutes is general (NC-2 (a)) and stays.
            assertThat(repo).contains("\"walkMinutes\":34")
            val parsed = serializer(target).parse(repo) // checksum valid
            assertThat(parsed.data.medications).isEmpty()
            // A-6: writeSeq is the newest non-module stamp.
            val expected = serializer(source).snapshot().forScope(BackupScope.REPO).maxStamp()
            assertThat(root.getValue("writeSeq").jsonPrimitive.content.toLong()).isEqualTo(expected)
        }

    @Test
    fun `F48_E2 unknown module enums restore safely - symptom OTHER with its name in the note, status and site null`() =
        runTest {
            BackupSeed.seedV4(source.db)
            val future = rewrite(serializer(source).export()) { data ->
                fun JsonObject.with(vararg kv: Pair<String, String>) =
                    JsonObject(this + kv.map { (k, v) -> k to JsonPrimitive(v) })
                val effects = (data.getValue("medSideEffects") as JsonArray).map {
                    val row = it.jsonObject
                    if (row.getValue("id").jsonPrimitive.content == "se-2026-11-06-NAUSEA") {
                        row.with("symptom" to "TINGLING", "severity" to "EXTREME")
                    } else {
                        row
                    }
                }
                val doses = (data.getValue("medDoses") as JsonArray).map {
                    it.jsonObject.with("status" to "HALF", "site" to "ELBOW")
                }
                val meds = (data.getValue("medications") as JsonArray).map {
                    it.jsonObject.with("form" to "PATCH", "schedule" to "MONTHLY")
                }
                val tasks = (data.getValue("medTasks") as JsonArray).map { it.jsonObject.with("kind" to "SCAN") }
                JsonObject(
                    data + ("medSideEffects" to JsonArray(effects)) + ("medDoses" to JsonArray(doses)) +
                        ("medications" to JsonArray(meds)) + ("medTasks" to JsonArray(tasks)),
                )
            }
            val s = serializer(target)
            s.restore(s.parse(future), RestoreMode.REPLACE)
            val effect = target.db.medSideEffectDao().get("se-2026-11-06-NAUSEA")!!
            assertThat(effect.symptom).isEqualTo(Symptom.OTHER)
            assertThat(effect.note).isEqualTo("TINGLING")
            assertThat(effect.severity).isEqualTo(Severity.MODERATE)
            assertThat(target.db.medDoseDao().all().map { it.status }.toSet()).containsExactly(null) // never TAKEN
            assertThat(target.db.medDoseDao().all().map { it.site }.toSet()).containsExactly(null)
            assertThat(target.db.medicationDao().all().map { it.form }.toSet()).containsExactly(MedForm.OTHER)
            assertThat(target.db.medicationDao().all().map { it.schedule }.toSet()).containsExactly(MedSchedule.NONE)
            assertThat(target.db.medTaskDao().all().map { it.kind.name }.toSet()).containsExactly("OTHER")
        }

    @Test
    fun `F46_R2 1_7's guard refuses a format-4 file - this app refuses CURRENT + 1`() = runTest {
        // on purpose (016 T722): 1.9.7 writes format 5 (FR-MA121); "CURRENT + 1" is now 6.
        assertThat(FormatConverters.CURRENT).isEqualTo(5)
        assertThat(FormatConverters.CURRENT > V1_7_FORMAT).isTrue() // what 1.7's checkFormat computes
        val next = rewrite(serializer(source).export()) { it }.replace(
            "\"formatVersion\":5",
            "\"formatVersion\":6",
        )
        val e = runCatching { serializer(target).parse(next) }.exceptionOrNull() as BackupException
        assertThat(e.reason).isEqualTo(BackupException.Reason.NEWER_FORMAT)
    }

    @Test
    fun `v3 to v4 fills the module keys empty and walkMinutes null - a value the file has wins`() = runTest {
        val parsed = serializer(target).parse(fixture(3))
        assertThat(parsed.data.medSettings).isNull()
        assertThat(parsed.data.medDoses).isEmpty()
        assertThat(parsed.data.stepDays.map { it.walkMinutes }.toSet()).containsExactly(null)
    }

    private companion object {
        const val V1_7_FORMAT = 3
    }
}
