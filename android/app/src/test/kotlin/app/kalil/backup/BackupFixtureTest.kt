package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.settings.CupSetting
import app.kalil.data.settings.DrinkNutrition
import app.kalil.data.settings.PortableSettings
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

    @Test
    fun `G1 the v1 fixture converts to v2 - the new columns get their defaults`() = runTest {
        val s = serializer()
        val parsed = s.parse(File("src/test/resources/fixtures/backup-v1.json").readText())
        assertThat(parsed.meta.formatVersion).isEqualTo(1)
        s.restore(parsed, RestoreMode.REPLACE)
        assertThat(t.db.waterEntryDao().all().single().drink).isEqualTo("water")
        assertThat(t.db.fastLogDao().all().single().kind).isEqualTo(app.kalil.core.model.FastKind.PLANNED)
        val food = t.db.libraryFoodDao().all().single()
        assertThat(food.origin).isEqualTo(app.kalil.core.model.FoodOrigin.LEARNED)
        assertThat(food.servingsJson).isNull()
        assertThat(t.db.foodEntryDao().get("e1")!!.claudeFingerprint).isNull()
        assertThat(parsed.data.settings?.fastBreakKcal).isNull() // absent = the phone keeps its own
    }

    @Test
    fun `G1 the v2 fixture keeps the new settings`() = runTest {
        val parsed = serializer().parse(File("src/test/resources/fixtures/backup-v2.json").readText())
        assertThat(parsed.meta.formatVersion).isEqualTo(2)
        assertThat(parsed.meta.installId).isEqualTo("fixture-install")
        val settings = parsed.data.settings!!
        assertThat(settings.fastBreakKcal).isEqualTo(10)
        assertThat(settings.cups!!.map { it.ml }).containsExactly(250, 500).inOrder()
        assertThat(settings.drinkOverrides!!.getValue("cola").kcal).isEqualTo(42.0)
    }

    /** One-off generator: KALIL_WRITE_FIXTURE=1 ./gradlew :app:testDebugUnitTest --tests '*BackupFixture*'. */
    @Test
    fun `write current fixture`() = runTest {
        assumeTrue(System.getenv("KALIL_WRITE_FIXTURE") == "1")
        BackupSeed.seed(t.db)
        BackupSeed.seedV3(t.db) // v3 (1.7.0): estimates, a pending photo, day states, skips, CLOSE_DAY
        BackupSeed.seedV4(t.db) // v4 (1.8.0, 009): the medication module (invented names) + walking minutes
        BackupSeed.seedV5(t.db) // v5 (1.9.7, 016): ingredient, mg, evening, supply, hunger
        val target = File("src/test/resources/fixtures/backup-v${FormatConverters.CURRENT}.json")
        check(!target.exists()) { "Fixtures are frozen; never overwrite ${target.name}" }
        val pretty = kotlinx.serialization.json.Json { prettyPrint = true }
        // v2 (1.4.0): the new settings fields and the installId travel too.
        val v2 = PortableSettings(
            fastBreakKcal = 10,
            cups = listOf(CupSetting("c1", "Glass", "water", 250, 0), CupSetting("c2", "Bottle", "water", 500, 1)),
            drinkOverrides = mapOf("cola" to DrinkNutrition(kcal = 42.0, carbsG = 10.6)),
        )
        val writer = BackupSerializer(
            t.db,
            t.clock,
            appVersion = "1.9.7",
            deviceId = "fixture-device",
            portableSettings = { v2 },
            appId = "app.kalil.beta",
            installId = "fixture-install",
        )
        target.writeText(
            pretty.encodeToString(
                kotlinx.serialization.json.JsonElement.serializer(),
                kotlinx.serialization.json.Json.parseToJsonElement(writer.export()),
            ) + "\n",
        )
    }
}

private inline fun <R> TestDb.use(block: (TestDb) -> R): R = try {
    block(this)
} finally {
    close()
}
