package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/** contracts/backup-format.md › Tests (required). */
@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    private val source = TestDb()
    private val target = TestDb()

    @After fun close() {
        source.close()
        target.close()
    }

    private fun serializer(t: TestDb) = BackupSerializer(t.db, t.clock, appVersion = "0.1.0", deviceId = "device-1")

    @Test
    fun `round trip - export, wipe, import (replace) gives an identical database`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export()

        val envelope = Json.parseToJsonElement(text).jsonObject
        assertThat(envelope["app"]!!.jsonPrimitive.content).isEqualTo("kalil")
        assertThat(envelope["formatVersion"]!!.jsonPrimitive.content).isEqualTo("1")
        assertThat(envelope["checksum"]!!.jsonPrimitive.content).hasLength(64)

        val restored = serializer(target).run { restore(parse(text), RestoreMode.REPLACE) }
        assertThat(restored.totalRecords).isEqualTo(23)
        assertThat(serializer(target).snapshot()).isEqualTo(serializer(source).snapshot())
    }

    @Test
    fun `replace wipes local-only rows`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export()
        target.db.waterEntryDao().upsert(
            app.kalil.data.entity.WaterEntryEntity("local-only", 1, 1, null, 1, 0, "2026-11-08", 500),
        )
        serializer(target).run { restore(parse(text), RestoreMode.REPLACE) }
        assertThat(target.db.waterEntryDao().all().map { it.id }).containsExactly("w1")
    }

    @Test
    fun `merge keeps newer local edits and local-only rows, takes newer backup rows`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export()
        BackupSeed.seed(target.db)
        val newerLocal = target.db.weightEntryDao().all().single().copy(kg = 91.0, updatedAt = BackupSeed.T + 100)
        target.db.weightEntryDao().upsert(newerLocal)
        target.db.waterEntryDao().upsert(
            app.kalil.data.entity.WaterEntryEntity("local-only", 1, 1, null, 1, 0, "2026-11-08", 500),
        )
        val olderLocalLibrary = target.db.libraryFoodDao().all().single().copy(
            useCount = 1,
            updatedAt =
                BackupSeed.T - 5,
        )
        target.db.libraryFoodDao().upsert(olderLocalLibrary)

        serializer(target).run { restore(parse(text), RestoreMode.MERGE) }

        assertThat(target.db.weightEntryDao().all().single().kg).isEqualTo(91.0)
        assertThat(target.db.waterEntryDao().all().map { it.id }).containsExactly("w1", "local-only")
        assertThat(target.db.libraryFoodDao().all().single().useCount).isEqualTo(3)
    }

    @Test
    fun `corrupted checksum is rejected with a clear reason`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export().replace("92.4", "93.4")
        val e = assertThrows(BackupException::class.java) { serializer(target).parse(text) }
        assertThat(e.reason).isEqualTo(BackupException.Reason.CHECKSUM_MISMATCH)
    }

    @Test
    fun `not a kalil file, broken json and newer format are rejected`() = runTest {
        val s = serializer(target)
        assertThat(assertThrows(BackupException::class.java) { s.parse("{nope") }.reason)
            .isEqualTo(BackupException.Reason.INVALID_JSON)
        assertThat(assertThrows(BackupException::class.java) { s.parse("{\"app\":\"other\"}") }.reason)
            .isEqualTo(BackupException.Reason.NOT_KALIL)
        BackupSeed.seed(source.db)
        val future = serializer(source).export().replace("\"formatVersion\":1", "\"formatVersion\":99")
        assertThat(assertThrows(BackupException::class.java) { s.parse(future) }.reason)
            .isEqualTo(BackupException.Reason.NEWER_FORMAT)
    }

    @Test
    fun `checksum ignores formatting - pretty printed file still verifies`() = runTest {
        BackupSeed.seed(source.db)
        val compact = serializer(source).export()
        val pretty = Json { prettyPrint = true }.encodeToString(
            kotlinx.serialization.json.JsonElement.serializer(),
            Json.parseToJsonElement(compact),
        )
        serializer(target).run { restore(parse(pretty), RestoreMode.REPLACE) }
        assertThat(serializer(target).snapshot()).isEqualTo(serializer(source).snapshot())
    }
}
