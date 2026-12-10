package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.Ingredient
import app.kalil.data.TestDb
import app.kalil.data.entity.MedHungerEntity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 016 T722 (FR-MA121, A-9; plan §2.2): backup format 5 — the schema-7 module fields and `medHunger` travel in FULL
 * files, never in a REPO snapshot; v1…v4 files convert with defaults; an unknown ingredient restores as null.
 */
@RunWith(AndroidJUnit4::class)
class F97BackupFormat5Test {
    private val source = TestDb()
    private val target = TestDb()

    @After fun close() {
        source.close()
        target.close()
    }

    private fun serializer(t: TestDb) = BackupSerializer(t.db, t.clock, appVersion = "1.9.7", deviceId = "device-9")

    private fun fixture(n: Int) = File("src/test/resources/fixtures/backup-v$n.json").readText()

    private fun rewrite(text: String, edit: (JsonObject) -> JsonObject): String {
        val root = Json.parseToJsonElement(text).jsonObject
        val data = edit(root.getValue("data").jsonObject)
        return JsonObject(root + ("data" to data) + ("checksum" to JsonPrimitive(BackupSerializer.checksum(data))))
            .toString()
    }

    private suspend fun seedAll(t: TestDb) {
        BackupSeed.seed(t.db)
        BackupSeed.seedV4(t.db)
        BackupSeed.seedV5(t.db)
    }

    @Test
    fun `F97_G2 the v5 fixture restores exact values - ingredient, mg, evening, supply, hunger incl a tombstone`() =
        runTest {
            val s = serializer(target)
            s.restore(s.parse(fixture(5)), RestoreMode.REPLACE)
            val med = target.db.medicationDao().get("med1")!!
            assertThat(med.ingredient).isEqualTo(Ingredient.TIRZEPATIDE)
            assertThat(med.doseMg).isEqualTo(2.5)
            assertThat(med.eveMin).isEqualTo(19 * 60 + 30)
            assertThat(listOf(med.supplyPerPack, med.supplyCount)).containsExactly(4, 3).inOrder()
            assertThat(target.db.medicationDao().get("med2")!!.eveOn).isTrue()
            assertThat(target.db.medDoseDao().get("dose-med1-2026-11-05")!!.doseMg).isEqualTo(2.5)
            val hunger = target.db.medHungerDao().all().sortedBy { it.id }
            assertThat(hunger.map { it.value }).containsExactly(6, 0).inOrder()
            assertThat(hunger[1].deletedAt).isNotNull()
        }

    @Test
    fun `F97_G2 v1 to v4 fixtures convert to v5 - module defaults eveOn true, eveMin 1200, nulls, no hunger`() =
        runTest {
            for (n in 1..4) {
                val parsed = serializer(target).parse(fixture(n))
                assertThat(parsed.data.medHunger).isEmpty()
                parsed.data.medications.forEach {
                    assertThat(it.eveOn).isTrue()
                    assertThat(it.eveMin).isEqualTo(1200)
                    assertThat(listOf(it.ingredient, it.doseMg, it.supplyPerPack, it.supplyCount, it.supplySetAt))
                        .containsExactly(null, null, null, null, null)
                }
                parsed.data.medDoses.forEach { assertThat(it.doseMg).isNull() }
            }
            assertThat(serializer(target).parse(fixture(4)).data.medications).isNotEmpty()
        }

    @Test
    fun `F97_G2 a v5 round trip is byte-stable`() = runTest {
        seedAll(source)
        val first = serializer(source).export(serializer(source).snapshot())
        val s = serializer(target)
        s.restore(s.parse(first), RestoreMode.REPLACE)
        val again = serializer(target).export(serializer(target).snapshot())

        fun data(text: String) = Json.parseToJsonElement(text).jsonObject.getValue("data")
        assertThat(BackupSerializer.canonical(data(again))).isEqualTo(BackupSerializer.canonical(data(first)))
    }

    @Test
    fun `F97_G3 a REPO snapshot has no module keys - no medHunger, no mg, no supply, no ingredient`() = runTest {
        seedAll(source)
        val repo = serializer(source).export(serializer(source).snapshot(), BackupScope.REPO)
        val data = Json.parseToJsonElement(repo).jsonObject.getValue("data").jsonObject
        assertThat(BackupData.MODULE_KEYS).contains("medHunger")
        BackupData.MODULE_KEYS.forEach { assertThat(data).doesNotContainKey(it) }
        listOf("TIRZEPATIDE", "supplyPerPack", "doseMg", "hunger-", "eveMin").forEach {
            assertThat(repo).doesNotContain(it)
        }
        assertThat(source.db.medHungerDao().all()).isNotEmpty()
    }

    @Test
    fun `F97_G3 A-9 a hunger save makes no REPO snapshot newer - maxStamp of REPO ignores module rows`() = runTest {
        seedAll(source)
        val before = serializer(source).snapshot().forScope(BackupScope.REPO).maxStamp()
        source.db.medHungerDao().upsert(
            MedHungerEntity("hunger-2026-12-01", 1, Long.MAX_VALUE / 2, null, "2026-12-01", 3),
        )
        val after = serializer(source).snapshot().forScope(BackupScope.REPO).maxStamp()
        assertThat(after).isEqualTo(before)
    }

    @Test
    fun `F97_B1 an unknown ingredient restores as null - never a wrong model`() = runTest {
        seedAll(source)
        val file = rewrite(serializer(source).export(serializer(source).snapshot())) { data ->
            val meds = data.getValue("medications").jsonArray.map { row ->
                JsonObject(row.jsonObject + ("ingredient" to JsonPrimitive("RETATRUTIDE")))
            }
            JsonObject(data + ("medications" to JsonArray(meds)))
        }
        val s = serializer(target)
        s.restore(s.parse(file), RestoreMode.REPLACE)
        assertThat(target.db.medicationDao().all().map { it.ingredient }.toSet()).containsExactly(null)
        assertThat(target.db.medicationDao().get("med1")!!.doseMg).isEqualTo(2.5)
    }

    @Test
    fun `F97_M1 a Replace with a module file replaces medHunger too - a file without the module keeps it`() = runTest {
        seedAll(source)
        val withModule = serializer(source).export(serializer(source).snapshot())
        target.db.medHungerDao().upsert(MedHungerEntity("hunger-2026-12-02", 1, 2, null, "2026-12-02", 9))
        val s = serializer(target)
        s.restore(s.parse(withModule), RestoreMode.REPLACE)
        assertThat(target.db.medHungerDao().all().map { it.id })
            .containsExactly("hunger-2026-11-08", "hunger-2026-11-09")
        // A REPO file (no module) never touches the module tables on a Replace (A-1).
        val repo = serializer(source).export(serializer(source).snapshot(), BackupScope.REPO)
        s.restore(s.parse(repo), RestoreMode.REPLACE)
        assertThat(target.db.medHungerDao().all()).hasSize(2)
    }
}
