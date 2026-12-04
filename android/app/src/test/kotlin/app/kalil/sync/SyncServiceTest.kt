package app.kalil.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.food.PhotoStore
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/** T050: push = one commit of app-owned files; pull = Claude run time + coach notes; errors recorded. */
@RunWith(AndroidJUnit4::class)
class SyncServiceTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }

    @After fun close() {
        t.close()
        server.close()
    }

    private class Env(val sync: SyncService, val settings: SettingsStore, val secrets: SecretStore)

    private val adoptionDir by lazy { tmp.newFolder("adoption") }

    private suspend fun TestScope.env(configured: Boolean = true, steps: Set<PullStep> = emptySet()): Env {
        val dir = tmp.newFolder()
        AeadConfig.register()
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val secrets =
            SecretStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(dir, "k.preferences_pb")
                },
                aead,
            )
        val settings =
            SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "s.preferences_pb") })
        if (configured) {
            secrets.set(SecretKey.GITHUB_TOKEN, "t0k")
            settings.setDataRepo("o/r")
        }
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val local = app.kalil.data.local.DeviceLocalStore(adoptionDir)
        val exporter = DataRepoExporter(
            t.db,
            FoodRepository(t.db, t.dayClock),
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) {
                error("no folder")
            },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val factory = GitHubClientFactory {
            token,
            repo,
            ->
            GitHubClient(OkHttpClient(), token, repo, baseUrl = server.url("/").toString())
        }
        return Env(
            SyncService(t.db, exporter, settings, secrets, t.dayClock, factory, steps, local),
            settings,
            secrets,
        )
    }

    @Test
    fun `not configured - nothing is sent`() = runTest {
        BackupSeed.seed(t.db)
        val e = env(configured = false)
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.NotConfigured)
        assertThat(e.sync.pull()).isEqualTo(SyncOutcome.NotConfigured)
        assertThat(fake.commits).isEmpty()
    }

    @Test
    fun `push commits once and never touches Claude-owned paths, pull reads run time and coach notes`() = runTest {
        BackupSeed.seed(t.db)
        fake.externalCommit("memory/coach-notes.md", "# Focus: protein at breakfast")
        fake.externalCommit("review/last-run.json", """{"time":"2026-11-07T13:00:00+07:00","messages":2}""")
        val e = env()

        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(fake.commits).hasSize(1) // one commit per push batch
        assertThat(fake.files.keys).containsAtLeast("profile.json", "state/now.json", "snapshot/latest.json")
        assertThat(String(fake.files.getValue("memory/coach-notes.md"))).isEqualTo("# Focus: protein at breakfast")
        assertThat(e.settings.current().lastPushAt).isEqualTo(t.clock.millis())

        assertThat(e.sync.pull()).isEqualTo(SyncOutcome.Done)
        val s = e.settings.current()
        assertThat(
            s.lastClaudeRunAt,
        ).isEqualTo(java.time.OffsetDateTime.parse("2026-11-07T13:00:00+07:00").toInstant().toEpochMilli())
        assertThat(t.db.coachNoteDao().all().single().content).isEqualTo("# Focus: protein at breakfast")
        e.sync.pull() // same sha → no duplicate note
        assertThat(t.db.coachNoteDao().all()).hasSize(1)
    }

    @Test
    fun `F06_R2 a weekly summary is written once - Claude's edits are never overwritten (review M1)`() = runTest {
        BackupSeed.seed(t.db)
        val stats = app.kalil.core.coach.WeeklyStats(5, 1900, 4, 110, 6, "2/3", 7000, -0.4)
        t.db.weeklySummaryDao().upsert(
            app.kalil.data.entity.WeeklySummaryEntity(
                "ws1",
                5,
                5,
                null,
                "2026-11-01",
                app.kalil.coach.WeeklySummary.json.encodeToString(app.kalil.core.coach.WeeklyStats.serializer(), stats),
                null,
                5,
            ),
        )
        val e = env()
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(String(fake.files.getValue("summaries/weekly/2026-W45.md"))).contains("Days logged: 5/7")
        fake.externalCommit("summaries/weekly/2026-W45.md", "# Week\n\n## Narrative\n\nClaude's text")
        app.kalil.data.local.DeviceLocalStore(adoptionDir).clearPushCursors() // e.g. a restore: all exported again
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(String(fake.files.getValue("summaries/weekly/2026-W45.md"))).contains("Claude's text")
    }

    @Test
    fun `F28_B5 SM-D-05 a pull never hides the Restore or Replace choice`() = runTest {
        fake.externalCommit("snapshot/latest.json", "{\"owner\":\"real data\"}")
        val e = env()
        BackupSeed.seed(t.db)
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.NeedsChoice)
        assertThat(e.sync.pull()).isEqualTo(SyncOutcome.Done) // the same worker run pulls right after
        assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_REMOTE_EXISTS)
        assertThat(e.sync.state()).isEqualTo(app.kalil.core.sync.SyncState.NeedsChoice)
        assertThat(e.sync.observeState().first()).isEqualTo(app.kalil.core.sync.SyncState.NeedsChoice)
        assertThat(fake.commits).isEmpty()
    }

    @Test
    fun `F28_B6 SM-D-06 a repo without a usable key says token missing instead of silently doing nothing`() = runTest {
        val e = env(configured = false)
        e.settings.setDataRepo("o/r") // the repo name came back with the restore; the key never travels
        BackupSeed.seed(t.db)
        assertThat(e.sync.state()).isEqualTo(app.kalil.core.sync.SyncState.TokenMissing)
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.NotConfigured)
        assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_TOKEN_MISSING)
        assertThat(e.sync.pull()).isEqualTo(SyncOutcome.NotConfigured)
        assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_TOKEN_MISSING) // a pull keeps it
        assertThat(fake.commits).isEmpty()
    }

    @Test
    fun `SM-D-16 a phone that hasn't adopted the repo never runs writing pull steps`() = runTest {
        fake.externalCommit("snapshot/latest.json", "{\"owner\":\"real data\"}")
        val ran = mutableListOf<String>()
        val writing = object : PullStep {
            override val writes = true

            override suspend fun run(client: GitHubClient): GitHubResult<Unit> {
                ran += "writing"
                return GitHubResult.Ok(Unit)
            }
        }
        val reading = PullStep {
            ran += "reading"
            GitHubResult.Ok(Unit)
        }
        val e = env(steps = linkedSetOf(writing, reading))
        assertThat(e.sync.pull()).isEqualTo(SyncOutcome.Done)
        assertThat(ran).containsExactly("reading")
        e.sync.adoptAndReplace()
        ran.clear()
        assertThat(e.sync.pull()).isEqualTo(SyncOutcome.Done)
        assertThat(ran).containsExactly("writing", "reading").inOrder()
    }

    @Test
    fun `SM-D-17 the push cursor is the DB's write stamp, never the clock at push time`() = runTest {
        BackupSeed.seed(t.db)
        val e = env()
        val local = app.kalil.data.local.DeviceLocalStore(adoptionDir)
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done) // set up at the right time
        t.advance(2 * 60 * 60_000L) // later the phone's clock runs 2 h ahead while it pushes
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        val cursor = local.pushCursor()!!
        assertThat(cursor).isLessThan(t.clock.millis())
        t.advance(-30 * 60_000L) // corrected (still after the last write); an edit now
        val w = t.db.weightEntryDao().all().single()
        t.db.weightEntryDao().upsert(w.copy(kg = 91.7, updatedAt = t.clock.millis()))
        assertThat(t.clock.millis()).isGreaterThan(cursor) // so "updatedAt > cursor" still pushes it
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(String(fake.files.getValue("snapshot/latest.json"))).contains("91.7")
    }

    @Test
    fun `SM-D-04 the snapshot goes with every push that has changes`() = runTest {
        BackupSeed.seed(t.db)
        val e = env()
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        t.advance(60_000)
        val w = t.db.weightEntryDao().all().single()
        t.db.weightEntryDao().upsert(w.copy(kg = 91.9, updatedAt = t.clock.millis()))
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(String(fake.files.getValue("snapshot/latest.json"))).contains("91.9") // not a day later
    }

    @Test
    fun `SM-D-07 Use this phone's data pushes everything again - nothing deleted stays on GitHub`() = runTest {
        BackupSeed.seed(t.db)
        val e = env()
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        val local = app.kalil.data.local.DeviceLocalStore(adoptionDir)
        assertThat(local.pushCursor()).isNotNull()
        e.sync.adoptAndReplace()
        assertThat(local.pushCursor()).isNull()
        assertThat(local.snapshotCursor()).isNull()
    }

    @Test
    fun `F12_B1 secrets never appear in any pushed file, the backup snapshot included (R12)`() = runTest {
        BackupSeed.seed(t.db)
        val e = env()
        val token = "github_pat_11SECRETSECRET0123456789_abcdef"
        e.secrets.set(SecretKey.GITHUB_TOKEN, token)
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(fake.files.keys).contains("snapshot/latest.json")
        fake.files.forEach { (path, bytes) ->
            val text = String(bytes)
            listOf(token, "SECRETSECRET").forEach {
                com.google.common.truth.Truth.assertWithMessage(path).that(text).doesNotContain(it)
            }
        }
    }

    @Test
    fun `bad token is recorded for Settings and is not retried`() = runTest {
        BackupSeed.seed(t.db)
        fake.tokenOk = false
        val e = env()
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Unauthorized)
        assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_UNAUTHORIZED)
        assertThat(e.settings.current().lastPushAt).isNull()
    }

    @Test
    fun `F07_M2 fresh install never overwrites data already on GitHub until the owner chooses`() = runTest {
        fake.externalCommit("snapshot/latest.json", "{\"owner\":\"real data\"}")
        val e = env()
        BackupSeed.seed(t.db)
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.NeedsChoice)
        assertThat(fake.commits).isEmpty()
        assertThat(String(fake.files.getValue("snapshot/latest.json"))).contains("real data")
        assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_REMOTE_EXISTS)
        assertThat(e.sync.pull()).isEqualTo(SyncOutcome.Done) // reading messages stays allowed

        e.sync.adoptAndReplace()
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(String(fake.files.getValue("snapshot/latest.json"))).doesNotContain("real data")
    }

    @Test
    fun `big pushes are split into commits of at most 200 files and 10 MB`() {
        val small = (1..450).map { RepoFile("days/$it.json", ByteArray(10)) }
        assertThat(SyncService.batches(small).map { it.size }).containsExactly(200, 200, 50).inOrder()
        val big = (1..3).map { RepoFile("photos/$it.jpg", ByteArray(6 * 1024 * 1024)) }
        assertThat(SyncService.batches(big).map { it.size }).containsExactly(1, 1, 1)
    }

    @Test
    fun `T590 FR-L12 a private repo - the push checks it first and goes on`() = runTest {
        BackupSeed.seed(t.db)
        val e = env()
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(fake.repoChecks.get()).isAtLeast(1)
        assertThat(fake.commits).isNotEmpty()
    }

    @Test
    fun `T590 FR-L12 a public repo - nothing is sent, the plain-words error`() = runTest {
        BackupSeed.seed(t.db)
        fake.isPrivate = false
        val e = env()
        assertThat(e.sync.push()).isEqualTo(SyncOutcome.Unauthorized)
        assertThat(fake.commits).isEmpty()
        assertThat(fake.files).isEmpty()
        assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_REPO_PUBLIC)
        // A pull with a writing step (the outbox clean-up) is refused too; a read-only pull isn't gated.
        val writer = object : PullStep {
            override suspend fun run(client: GitHubClient): GitHubResult<Unit> = error("must not run")

            override val writes: Boolean get() = true
        }
        app.kalil.data.local.DeviceLocalStore(adoptionDir).adopt("o/r")
        assertThat(env(steps = setOf(writer)).sync.pull()).isEqualTo(SyncOutcome.Unauthorized)
    }

    @Test
    fun `T590 A-18 404 - not found or the token can't see it, 401 - the token, network - retry, never public`() =
        runTest {
            BackupSeed.seed(t.db)
            fake.isPrivate = null
            val e = env()
            assertThat(e.sync.push()).isEqualTo(SyncOutcome.Unauthorized)
            assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_REPO_NOT_FOUND)
            fake.isPrivate = true
            fake.tokenOk = false
            assertThat(e.sync.push()).isEqualTo(SyncOutcome.Unauthorized)
            assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_UNAUTHORIZED)
            fake.tokenOk = true
            server.close() // offline
            assertThat(e.sync.push()).isEqualTo(SyncOutcome.Retry)
            assertThat(e.settings.current().syncError).isEqualTo(SyncService.ERROR_OFFLINE)
            assertThat(fake.commits).isEmpty()
        }
}
