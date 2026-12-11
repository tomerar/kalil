package app.kalil.health

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.coach.CoachContextLoader
import app.kalil.coach.FoodKnowledge
import app.kalil.core.coach.CoachContextBuilder
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.diagnostics.CrashLog
import app.kalil.food.PhotoStore
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import app.kalil.sync.DataRepoExporter
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * 012 SC-W3 (FR-W33, A-14, A-15, R70): after a 5:10 night was read, shown and put away (✕), no sleep value exists in
 * Room (every table), the settings DataStore or the device-local files (only the dismissed day), a backup (format 4),
 * the data-repo export, Claude's coach context or a crash report. Health Connect is a fake.
 */
@RunWith(AndroidJUnit4::class)
class T627SleepPrivacyTest {
    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val reader = FakeHealthReader().apply {
        granted = setOf(HealthConnectSleep.SLEEP)
        // 23:30 → 04:40 Bangkok = 5:10 (310 minutes)
        nights = listOf(
            HealthReader.SleepRead(
                Instant.parse("2026-11-06T16:30:00Z").toEpochMilli(),
                Instant.parse("2026-11-06T21:40:00Z").toEpochMilli(),
            ),
        )
    }

    @After fun close() = t.close()

    private lateinit var settingsFile: File
    private lateinit var localDir: File
    private lateinit var settings: SettingsStore
    private lateinit var store: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
    private lateinit var local: DeviceLocalStore

    /** Seeds a full day, turns sleep on, reads the short night, shows the line and puts it away. */
    private suspend fun CoroutineScope.readShowDismiss(): HealthConnectSleep {
        settingsFile = File(tmp.newFolder("prefs"), "s.preferences_pb")
        store = PreferenceDataStoreFactory.create(scope = this) { settingsFile }
        settings = SettingsStore(store)
        localDir = tmp.newFolder("local")
        local = DeviceLocalStore(localDir)
        BackupSeed.seed(t.db)
        val sleep = HealthConnectSleep(reader, settings, local, t.dayClock)
        ShadowLog.clear()
        assertThat(sleep.onPermissionResult(setOf(HealthConnectSleep.SLEEP))).isTrue()
        assertThat(sleep.night.value!!.minutes).isEqualTo(MINUTES)
        assertThat(sleepLineMinutes(sleep.night.value, null, t.dayClock)).isEqualTo(MINUTES)
        sleep.dismiss(TODAY)
        assertThat(sleepLineMinutes(sleep.night.value, sleep.dismissed.value, t.dayClock)).isNull()
        // A failing read too: what it logs is checked below.
        reader.failure = IllegalStateException("night 23:30 to 04:40, $MINUTES min")
        sleep.readNow()
        reader.failure = null
        return sleep
    }

    /** Text that would give the night away: its length as H:MM or minutes, or a sleep word. */
    private fun assertNoSleep(where: String, text: String, allowKeys: Set<String> = emptySet()) {
        var rest = text
        allowKeys.forEach { rest = rest.replace(it, "") }
        // BUG-159: a random id (UUID, or a hex fingerprint) is no value of the night — „…-4a310b…“ read as 310 once
        // in a full run. Ids are taken out first; every other place a 310 could hide is still checked.
        rest = rest.replace(RANDOM_ID, "<id>")
        assertWithMessage("$where has 5:10").that(rest).doesNotContain("5:10")
        assertWithMessage("$where has 310").that(Regex("(?<![0-9.])310(?![0-9])").containsMatchIn(rest)).isFalse()
        assertWithMessage("$where has a sleep word").that(rest.contains("sleep", ignoreCase = true)).isFalse()
        assertWithMessage("$where has the Hebrew line").that(rest).doesNotContain("ישנת")
    }

    @Test
    fun `BUG-159 the check ignores 310 inside a random id and still finds the night everywhere else`() {
        val ids = "{\"id\":\"0b2a310c-1d2e-4f30-8a1b-2c3d4e5f6a7b\",\"fp\":\"9f310ab2c3d4e5f60718293a4b5c6d7e\"}"
        assertNoSleep("ids", ids)
        listOf("{\"minutes\":310}", "slept 310 min", "{\"m\":\"310\"}", "id 0b2a310c and 310").forEach { text ->
            assertWithMessage(text).that(runCatching { assertNoSleep("probe", text) }.isFailure).isTrue()
        }
    }

    @Test
    fun `SCW3_room no table holds a sleep value or a sleep column`() = runTest {
        readShowDismiss()
        val tables = t.db.query(SimpleSQLiteQuery("SELECT name FROM sqlite_master WHERE type = 'table'")).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertThat(tables).contains("food_entry")
        tables.forEach { table ->
            t.db.query(SimpleSQLiteQuery("SELECT * FROM `$table`")).use { c ->
                c.columnNames.forEach { assertWithMessage("$table.$it").that(it.contains("sleep", true)).isFalse() }
                while (c.moveToNext()) {
                    for (i in 0 until c.columnCount) {
                        when (c.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_STRING -> assertNoSleep("$table row", c.getString(i))
                            android.database.Cursor.FIELD_TYPE_INTEGER ->
                                assertWithMessage("$table.${c.columnNames[i]}").that(c.getLong(i))
                                    .isNotEqualTo(MINUTES.toLong())
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `SCW3_stores the DataStore holds only the switch, the device-local files only the dismissed day`() = runTest {
        readShowDismiss()
        val prefs = store.data.first().asMap().mapKeys { it.key.name }
        assertThat(prefs).containsKey("health_connect_sleep")
        prefs.forEach { (key, value) ->
            if (key.contains("sleep", ignoreCase = true)) {
                assertWithMessage(key).that(key).isAnyOf("health_connect_sleep", "health_connect_sleep_denied")
                assertWithMessage(key).that(value).isInstanceOf(Boolean::class.javaObjectType)
            }
            assertWithMessage(key).that(value).isNotEqualTo(MINUTES)
            assertWithMessage(key).that(value).isNotEqualTo(MINUTES.toLong())
        }
        assertNoSleep(
            "settings file",
            String(settingsFile.readBytes(), Charsets.ISO_8859_1),
            setOf("health_connect_sleep_denied", "health_connect_sleep"),
        )
        val files = localDir.walkTopDown().filter { it.isFile }.toList()
        assertThat(files).isNotEmpty()
        val all = files.joinToString("\n") { it.readText() }
        assertThat(all).contains("sleepLineHidden=2026-11-07")
        files.forEach { f ->
            val lines = f.readLines().filterNot { it.startsWith("#") || it.startsWith("sleepLineHidden=") }
            assertNoSleep(f.name, lines.joinToString("\n"))
        }
    }

    @Test
    fun `F68_R2 SCW3_backup a format-4 backup carries no sleep field or value`() = runTest {
        readShowDismiss()
        val json = BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) { error("no folder") }.exportJson()
        // on purpose (016 T722): the current format (5 since 1.9.7).
        assertThat(json).contains("\"formatVersion\":${app.kalil.backup.FormatConverters.CURRENT}")
        assertNoSleep("backup", json)
    }

    @Test
    fun `F68_R2 SCW3_repo the data-repo export has no sleep anywhere`() = runTest {
        readShowDismiss()
        val exporter = DataRepoExporter(
            t.db,
            FoodRepository(t.db, t.dayClock),
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val files = exporter.export(sinceMillis = null)
        assertThat(files.map { it.path }).contains("state/now.json")
        files.forEach { f -> f.bytes?.let { assertNoSleep(f.path, String(it)) } }
    }

    @Test
    fun `F68_R2 SCW3_coach Claude's coach context has no sleep`() = runTest {
        readShowDismiss()
        val loader = CoachContextLoader(
            t.db,
            FoodRepository(t.db, t.dayClock),
            HabitsRepository(t.db, t.dayClock),
            MovementRepository(t.db, t.dayClock),
            InsightsLoader(t.db, t.dayClock),
            FoodKnowledge(ctx),
            t.dayClock,
        )
        listOf("en", "he").forEach { lang ->
            val text = CoachContextBuilder.build(loader.load(lang)!!)
            assertThat(text).isNotEmpty()
            assertNoSleep("coach $lang", text)
            assertNoSleep("prompt $lang", CoachContextBuilder.systemPrompt(lang))
        }
    }

    @Test
    fun `SCW3_crash A-15 the log and a crash report carry the exception class only`() = runTest {
        readShowDismiss()
        val log = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable ?: ""}" }
        assertThat(log).contains("IllegalStateException")
        assertThat(log).doesNotContain("23:30")
        assertThat(log).doesNotContain("04:40")
        assertNoSleep("log", log)
        val error = RuntimeException("boom").apply { stackTrace = emptyArray() }
        val report = CrashLog.report("main", error, log)
        assertThat(report).contains("Kalil crash report")
        // BUG-132: the report's own wall-clock line (`time: 2026-12-07T05:10:21…`) is the crash time, not sleep data;
        // a crash at 05:10 must not read as the night's 5:10.
        val crashTime = report.lineSequence().single { it.startsWith("time: ") }
        assertNoSleep("crash report", report, allowKeys = setOf(crashTime))
    }

    @Test
    fun `SCW3_switch_off nothing is read, no line, nothing written`() = runTest {
        settingsFile = File(tmp.newFolder("prefs"), "s.preferences_pb")
        settings = SettingsStore(PreferenceDataStoreFactory.create(scope = this) { settingsFile })
        localDir = tmp.newFolder("local")
        local = DeviceLocalStore(localDir)
        val sleep = HealthConnectSleep(reader, settings, local, t.dayClock)
        assertThat(settings.healthConnectSleep.first()).isFalse()
        assertThat(sleep.onForeground()).isFalse()
        assertThat(reader.sleepReads).isEqualTo(0)
        assertThat(sleep.night.value).isNull()
        assertThat(sleepLineMinutes(sleep.night.value, null, t.dayClock)).isNull()
        assertThat(local.sleepLineHiddenOn()).isNull()
    }

    @Test
    fun `A-15 Diagnostics and the widgets never read the sleep keys`() {
        val root = File("src/main/kotlin/app/kalil")
        val sources = File(root, "widget").walkTopDown().filter { it.extension == "kt" }.toList() +
            File(root, "diagnostics").walkTopDown().filter { it.extension == "kt" } +
            File(root, "ui/settings/Diagnostics.kt")
        assertThat(sources.size).isAtLeast(3)
        sources.forEach { f ->
            val text = f.readText()
            listOf("HealthConnectSleep", "sleepLine", "SleepLine", "healthConnectSleep", "SleepNight").forEach {
                assertWithMessage("${f.path} reads $it").that(text).doesNotContain(it)
            }
        }
    }

    private companion object {
        const val MINUTES = 310

        /** A UUID (`DayClock.newId`) or a hex fingerprint of 16+ characters. */
        private const val HEX = "[0-9a-fA-F]"
        val RANDOM_ID = Regex("$HEX{8}-$HEX{4}-$HEX{4}-$HEX{4}-$HEX{12}|\\b[0-9a-f]{16,}\\b")
        val TODAY: LocalDate = LocalDate.parse("2026-11-07")
    }
}
