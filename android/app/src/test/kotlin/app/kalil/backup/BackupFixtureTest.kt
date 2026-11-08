package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Every historical backup format MUST keep restoring (Constitution I, FR-013). Fixtures in
 * src/test/resources/fixtures/backup-v*.json are frozen: never edit them — add a new one per
 * formatVersion (skill kalil-migration).
 */
@RunWith(AndroidJUnit4::class)
class BackupFixtureTest {
    private val t = TestDb()

    @After fun close() = t.close()

    private fun serializer() = BackupSerializer(t.db, t.clock, appVersion = "test", deviceId = "test")

    private val fixtures: List<File> =
        File("src/test/resources/fixtures").listFiles { f ->
            f.name.matches(Regex("""backup-v\d+\.json"""))
        }.orEmpty().toList()

    @Test
    fun `F02_E1 every committed fixture restores`() = runTest {
        assertWithMessage("fixtures present").that(fixtures.map { it.name }).contains("backup-v1.json")
        for (file in fixtures) {
            TestDb().use { db ->
                val s = BackupSerializer(db.db, db.clock, "test", "test")
                val report = s.restore(s.parse(file.readText()), RestoreMode.REPLACE)
                assertWithMessage(file.name).that(report.totalRecords).isGreaterThan(0)
            }
        }
    }

    @Test
    fun `v1 fixture restores exact values`() = runTest {
        val s = serializer()
        s.restore(s.parse(File("src/test/resources/fixtures/backup-v1.json").readText()), RestoreMode.REPLACE)
        val item = t.db.foodItemDao().forEntry("e1").single()
        assertThat(item.name).isEqualTo("שקשוקה")
        assertThat(item.kcal).isEqualTo(330.0)
        assertThat(t.db.weightEntryDao().forDay("2026-11-07")!!.kg).isEqualTo(92.4)
        assertThat(t.db.foodEntryDao().get("e2")!!.deletedAt).isNotNull() // tombstones survive
        assertThat(t.db.profileDao().get()!!.proteinTargetG).isEqualTo(140)
        assertThat(t.db.claudeMessageDao().all().single().title).isEqualTo("תיקון לארוחת הצהריים")
    }

    /** One-off generator: KALIL_WRITE_FIXTURE=1 ./gradlew :app:testDebugUnitTest --tests '*BackupFixture*'. */
    @Test
    fun `write current fixture`() = runTest {
        assumeTrue(System.getenv("KALIL_WRITE_FIXTURE") == "1")
        BackupSeed.seed(t.db)
        val target = File("src/test/resources/fixtures/backup-v${FormatConverters.CURRENT}.json")
        check(!target.exists()) { "Fixtures are frozen; never overwrite ${target.name}" }
        val pretty = kotlinx.serialization.json.Json { prettyPrint = true }
        target.writeText(
            pretty.encodeToString(
                kotlinx.serialization.json.JsonElement.serializer(),
                kotlinx.serialization.json.Json.parseToJsonElement(serializer().export()),
            ) + "\n",
        )
    }
}

private inline fun <R> TestDb.use(block: (TestDb) -> R): R = try {
    block(this)
} finally {
    close()
}
