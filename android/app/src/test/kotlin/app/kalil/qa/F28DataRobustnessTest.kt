package app.kalil.qa

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.backup.DataMutex
import app.kalil.backup.ParsedBackup
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.sync.SyncState
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.food.PhotoStore
import app.kalil.habits.CravingTimer
import app.kalil.sync.DataRepoExporter
import app.kalil.sync.FakeGitHub
import app.kalil.sync.GitHubClient
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.GitHubRestore
import app.kalil.sync.SyncOutcome
import app.kalil.sync.SyncService
import app.kalil.ui.settings.ClaudeSyncContent
import app.kalil.ui.settings.ClaudeSyncUiState
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File

/**
 * T448a — F28 data cases (004 Phase 20.5): restore + push, GitHub restore, token after a reinstall, restore during a
 * push. The other F28 data cases live next to the code they guard (case → test in ops/qa/coverage.md):
 * B1–B3 BackupServiceTest, B5 SyncServiceTest, B8 BackupServiceTest, M1 also RestoreServiceTest (SM-D-09).
 * Clock: Sat 2026-11-07 13:00 Bangkok (TestDb). GitHub = FakeGitHub; DataStores on a real IO scope.
 */
@RunWith(AndroidJUnit4::class)
class F28DataRobustnessTest {
    @get:Rule val tmp = TemporaryFolder()

    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val t = TestDb()
    private val other = TestDb()
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After fun close() {
        io.cancel()
        t.close()
        other.close()
        server.close()
    }

    private val clients = GitHubClientFactory { token, repo ->
        GitHubClient(OkHttpClient(), token, repo, baseUrl = server.url("/").toString())
    }

    /** One install of Kalil: its own database, DataStores, device-local store and the one DataMutex. */
    private inner class Phone(val d: TestDb, dir: File, aead: Aead, scope: CoroutineScope) {
        val secrets =
            SecretStore(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "k.preferences_pb") }, aead)
        val settings = SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") })
        val local = DeviceLocalStore(File(dir, "local"))
        val mutex = DataMutex()
        val food = FoodRepository(d.db, d.dayClock)
        val backup = BackupService(ctx, d.db, d.clock, d.dayClock, settings, local, mutex) { error("no folder") }
        val sync = SyncService(
            d.db,
            DataRepoExporter(
                d.db,
                food,
                backup,
                PhotoStore(ctx, d.dayClock),
                settings,
                d.dayClock,
                CravingTimer(ctx, d.dayClock),
            ),
            settings,
            secrets,
            d.dayClock,
            clients,
            emptySet(),
            local,
            mutex,
        )
        val restore = RestoreService(d.db, backup, settings, { error("no folder") }, d.clock, secrets, food.writeClock)
        val gitHub = GitHubRestore(clients, restore, backup, secrets)

        suspend fun connect() {
            secrets.set(SecretKey.GITHUB_TOKEN, "t0k")
            settings.setDataRepo("o/r")
        }

        suspend fun meal(name: String, day: String? = null) =
            food.log(
                FoodSource.MANUAL,
                listOf(NewItem(name, 200.0, 300.0, 10.0, 30.0, 10.0, ItemOrigin.MANUAL)),
                day = day,
            )

        suspend fun export(): ParsedBackup = backup.serializer().let { it.parse(it.export()) }
    }

    private fun aead(): Aead {
        AeadConfig.register()
        return KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun phone(d: TestDb = t, dir: File = tmp.newFolder(), aead: Aead = aead(), scope: CoroutineScope = io) =
        Phone(d, dir, aead, scope)

    private fun text(path: String) = String(fake.files.getValue(path))

    /** Every path the commits since [from] wrote. */
    private fun pushedSince(from: Int) = fake.pushed.drop(from).flatten().toSet()

    @Test
    fun `F28_G1 Replace restore then push - every restored record goes up once, the old phone data leaves GitHub`() =
        runTest {
            val old = phone(other) // the backup comes from another install
            BackupSeed.seed(other.db)
            old.meal("Restored lasagna", day = "2026-11-01")
            val backup = old.export()

            val p = phone().apply { connect() }
            BackupSeed.seed(t.db)
            p.meal("Local toast")
            assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done) // adopts the empty repo, cursor set
            assertThat(p.local.pushCursor()).isNotNull()

            p.restore.restore(backup, RestoreMode.REPLACE)
            assertThat(p.local.pushCursor()).isNull() // SM-D-07: every restore resets the cursors
            assertThat(p.local.snapshotCursor()).isNull()

            val first = fake.pushed.size
            assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
            val sent = pushedSince(first)
            assertThat(sent).contains(DataRepoExporter.SNAPSHOT)
            assertThat(sent).contains("days/2026/11/2026-11-01.json")
            assertThat(text("days/2026/11/2026-11-01.json")).contains("Restored lasagna")
            assertThat(text(DataRepoExporter.SNAPSHOT)).contains("Restored lasagna")
            assertThat(text(DataRepoExporter.SNAPSHOT)).doesNotContain("Local toast") // Replace: gone from GitHub
            assertThat(text("days/2026/11/2026-11-07.json")).doesNotContain("Local toast")

            val second = fake.pushed.size
            assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
            // Once: nothing restored is sent again (only the always-fresh profile/state/today files).
            assertThat(pushedSince(second)).containsNoneOf(DataRepoExporter.SNAPSHOT, "days/2026/11/2026-11-01.json")
        }

    @Test
    fun `F28_B4 GitHub restore from the snapshot - it is pushed with every change, nothing older overwrites a day`() =
        runTest {
            val old = phone(other).apply { connect() }
            BackupSeed.seed(other.db)
            assertThat(old.sync.push()).isEqualTo(SyncOutcome.Done)
            other.advance(60_000)
            old.meal("Late dinner") // after the first push
            assertThat(old.sync.push()).isEqualTo(SyncOutcome.Done)
            val day = "days/2026/11/2026-11-07.json"
            assertThat(text(DataRepoExporter.SNAPSHOT)).contains("Late dinner") // SM-D-04: not a day later
            val daysBefore = fake.files.filterKeys { it.startsWith("days/") }.mapValues { String(it.value) }

            val p = phone() // a new phone: restore from GitHub
            val found = p.gitHub.scan("o/r", "t0k") as ScanResult.Found
            p.gitHub.restore(found.backup, RestoreMode.REPLACE, "o/r", "t0k")
            assertThat(p.food.observeDay("2026-11-07").first().flatMap { it.items }.map { it.name })
                .contains("Late dinner")

            assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
            daysBefore.forEach { (path, before) ->
                val names = Regex("\"name\":\"([^\"]+)\"").findAll(before).map { it.groupValues[1] }.toList()
                names.forEach { n -> assertThat(text(path)).contains("\"name\":\"$n\"") }
            }
            assertThat(text(day)).contains("Late dinner")
            assertThat(text(DataRepoExporter.SNAPSHOT)).contains("Late dinner")
        }

    @Test
    fun `F28_B6 reinstall without the token - token missing with its fix, never shown as set`() {
        val dir = tmp.newFolder()
        val state = runBlocking {
            val uninstalled = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            phone(dir = dir, scope = uninstalled).apply { connect() } // the old install had a working key
            uninstalled.cancel()
            // Reinstall: Auto Backup brings the DataStores back (repo name + encrypted key), the Keystore key is new.
            val restored = tmp.newFolder()
            dir.listFiles { f -> f.name.endsWith(".preferences_pb") }!!.forEach { it.copyTo(File(restored, it.name)) }
            val p = phone(dir = restored, aead = aead())
            BackupSeed.seed(t.db)
            assertThat(p.settings.current().dataRepo).isEqualTo("o/r")
            assertThat(p.secrets.observeIsSet(SecretKey.GITHUB_TOKEN).first()).isFalse()
            assertThat(p.sync.state()).isEqualTo(SyncState.TokenMissing)
            assertThat(p.sync.push()).isEqualTo(SyncOutcome.NotConfigured)
            assertThat(p.settings.current().syncError).isEqualTo(SyncService.ERROR_TOKEN_MISSING)
            assertThat(fake.commits).isEmpty()
            ClaudeSyncUiState(
                repo = "o/r",
                tokenSet = p.secrets.observeIsSet(SecretKey.GITHUB_TOKEN).first(),
                error = p.settings.current().syncError,
                syncState = p.sync.state(),
            )
        }
        compose.setContent { KalilTheme { ClaudeSyncContent(state, { _, _ -> }, {}, {}, {}) } }
        compose.onNodeWithText("The GitHub access key isn't on this phone. Add it again to keep sharing with Claude.")
            .assertExists()
        compose.onNodeWithText(ctx.getString(app.kalil.R.string.sync_fix_token)).assertExists()
        compose.onNodeWithText("Token saved (encrypted, never backed up)").assertDoesNotExist()
    }

    /** The phone's clock as a java.time.Clock that follows [TestDb.advance] (ClaudeActions takes one). */
    private val wallClock = object : java.time.Clock() {
        override fun getZone() = t.clock.zone

        override fun withZone(zone: java.time.ZoneId?) = t.clock.withZone(zone)

        override fun instant() = t.clock.instant()
    }

    @Test
    fun `F28_G2 clock set back 2 h after an edit - every later edit is still pushed (B1 WriteClock)`() = runTest {
        val p = phone().apply { connect() }
        BackupSeed.seed(t.db)
        val message = app.kalil.sync.OutboxImporter.parse(
            app.kalil.sync.OutboxImporterTest.fixture("question.json"),
            t.clock.millis(),
        )!!
        t.db.claudeMessageDao().upsert(message.copy(state = app.kalil.core.model.MessageState.NOTIFIED))
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        t.advance(60_000)
        p.meal("Edit at 13:01")
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done) // the cursor is at 13:01's write stamp now
        t.advance(-2 * HOUR_MS) // the phone's clock is set back 2 h (11:01)

        fun snapshot() = text(DataRepoExporter.SNAPSHOT)

        p.meal("Food after the jump") // the same process: its WriteClock already knows 13:01
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(snapshot()).contains("Food after the jump")

        // A new process: its one WriteClock (Hilt's singleton) reads the database's high-water mark first.
        val process = FoodRepository(t.db, t.dayClock)
        process.log(
            FoodSource.MANUAL,
            listOf(NewItem("Food in a new process", 100.0, 150.0, 5.0, 20.0, 5.0, ItemOrigin.MANUAL)),
        )
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(snapshot()).contains("Food in a new process")

        // Every other writer stamps the same way (BUG-023): workouts, life modes, Claude replies.
        app.kalil.movement.MovementRepository(t.db, t.dayClock, process.writeClock)
            .logWorkout(app.kalil.core.model.WorkoutType.RUN, 30, 5000, "Run after the jump")
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(snapshot()).contains("Run after the jump")

        app.kalil.lifemode.LifeModeRepository(t.db, t.dayClock, process.writeClock)
            .set(app.kalil.core.layout.LifeMode.TRAVEL)
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(snapshot()).contains("TRAVEL")

        val library = app.kalil.food.LibraryRepository(t.db.libraryFoodDao(), process, t.dayClock)
        app.kalil.claude.ClaudeActions(t.db, process, library, wallClock).reply(message.id, "Thanks, noted")
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(text("replies/${message.remoteId}.json")).contains("Thanks, noted")

        // A repository built by hand (no Hilt singleton at hand) reads the high-water mark at every stamp.
        app.kalil.movement.MovementRepository(t.db, t.dayClock)
            .logWorkout(app.kalil.core.model.WorkoutType.WALK, 20, 2000, "Walk by a hand-built repository")
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(snapshot()).contains("Walk by a hand-built repository")
    }

    /** M1: a Replace restore lands while the push uploads (DataMutex is free then); [pushedBefore]: a cursor. */
    private fun restoreDuringUpload(pushedBefore: Boolean) = runTest {
        val old = phone(other)
        BackupSeed.seed(other.db)
        old.meal("Restored lasagna")
        val backup = old.export()

        val p = phone().apply { connect() }
        BackupSeed.seed(t.db)
        if (pushedBefore) {
            assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
            t.advance(60_000)
        } else {
            p.sync.adoptAndReplace() // "Use this phone's data": cursors cleared, everything goes up next
        }
        p.meal("Local toast")

        var restore: kotlinx.coroutines.Deferred<*>? = null
        fake.onBlob = {
            restore = CoroutineScope(Dispatchers.Default).async { p.restore.restore(backup, RestoreMode.REPLACE) }
            // The upload goes on once the restore has written the data and reset the cursors (its locked part).
            val until = System.currentTimeMillis() + WAIT_MS
            while (!runBlocking { restoredYet(p) } && System.currentTimeMillis() < until) Thread.sleep(POLL_MS)
        }
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        val until = System.currentTimeMillis() + WAIT_MS
        while (restore?.isCompleted != true && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle() // the restore's language step runs on the main thread
            Thread.sleep(POLL_MS)
        }
        assertThat(restore?.isCompleted).isTrue()

        // The upload was one snapshot of the data before the restore — never a mix.
        assertThat(text(DataRepoExporter.SNAPSHOT)).contains("Local toast")
        assertThat(text(DataRepoExporter.SNAPSHOT)).doesNotContain("Restored lasagna")
        // The restore's reset won over the push's cursor update (G7): everything goes up again.
        assertThat(p.local.pushCursor()).isNull()
        assertThat(p.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(text(DataRepoExporter.SNAPSHOT)).contains("Restored lasagna")
        assertThat(text(DataRepoExporter.SNAPSHOT)).doesNotContain("Local toast")
        assertThat(text("days/2026/11/2026-11-07.json")).contains("Restored lasagna")
    }

    private suspend fun restoredYet(p: Phone) =
        p.food.observeDay("2026-11-07").first().any { e -> e.items.any { it.name == "Restored lasagna" } } &&
            p.local.pushCursor() == null

    @Test
    fun `F28_M1 restore during a push upload - the push sends one snapshot, the restore's cursor reset wins`() =
        restoreDuringUpload(pushedBefore = true)

    @Test
    fun `F28_M1 restore during the first push after Use this phone's data - the restored data still goes up`() =
        restoreDuringUpload(pushedBefore = false)

    private companion object {
        const val WAIT_MS = 10_000L
        const val POLL_MS = 10L
        const val HOUR_MS = 60 * 60_000L
    }
}
