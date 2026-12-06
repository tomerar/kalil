package app.kalil.data.corrupt

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.food.PhotoStore
import app.kalil.health.FakeHealthReader
import app.kalil.health.HealthConnectSleep
import app.kalil.health.HealthConnectWeights
import app.kalil.health.HealthConnectWorkouts
import app.kalil.health.HealthReader
import app.kalil.movement.MovementRepository
import app.kalil.sync.DataRepoExporter
import app.kalil.sync.FakeGitHub
import app.kalil.sync.GitHubClient
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.SyncOutcome
import app.kalil.sync.SyncService
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant

/**
 * 012 T631, A-2 (d): while the database is marked damaged, the writers refuse — the sync push and pull (Claude's
 * messages are an import), the data-repo export, the watch's workout import (also the one before a workout reminder,
 * A-22) and the sleep read. The folder backup is pinned in [F70CorruptDatabaseTest]. With the marker cleared, each
 * works again — so the refusal is the marker's, not the setup's.
 */
@RunWith(AndroidJUnit4::class)
class T631CorruptGuardsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val t = TestDb()
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }

    @Before fun mark() {
        File(ctx.filesDir, CorruptionState.DIR).deleteRecursively()
        CorruptionState.resetForTest()
        CorruptionState.attach(ctx.filesDir)
        CorruptionState.flag(ctx.filesDir)
    }

    @After fun close() {
        File(ctx.filesDir, CorruptionState.DIR).deleteRecursively()
        CorruptionState.resetForTest()
        t.close()
        server.close()
    }

    private fun TestScope.settings(name: String) = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "$name.preferences_pb") },
    )

    private fun TestScope.exporter(settings: SettingsStore) = DataRepoExporter(
        t.db,
        FoodRepository(t.db, t.dayClock),
        BackupService(ctx, t.db, t.clock, t.dayClock, settings, DeviceLocalStore(tmp.newFolder())) {
            error("no folder")
        },
        PhotoStore(ctx, t.dayClock),
        settings,
        t.dayClock,
        app.kalil.habits.CravingTimer(ctx, t.dayClock),
    )

    private suspend fun TestScope.sync(): SyncService {
        AeadConfig.register()
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val secrets = SecretStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "k.preferences_pb") },
            aead,
        ).apply { set(SecretKey.GITHUB_TOKEN, "t0k") }
        val settings = settings("sync").apply { setDataRepo("o/r") }
        val factory = GitHubClientFactory { token, repo ->
            GitHubClient(OkHttpClient(), token, repo, baseUrl = server.url("/").toString())
        }
        return SyncService(
            t.db,
            exporter(settings),
            settings,
            secrets,
            t.dayClock,
            factory,
            emptySet(),
            DeviceLocalStore(tmp.newFolder("adoption")),
        )
    }

    @Test
    fun `A-2 d sync push and pull and the repo export refuse while marked - nothing reaches GitHub`() = runTest {
        BackupSeed.seed(t.db)
        val sync = sync()
        assertThat(sync.push()).isEqualTo(SyncOutcome.NotConfigured)
        assertThat(sync.pull()).isEqualTo(SyncOutcome.NotConfigured)
        assertThat(fake.commits).isEmpty()
        assertThat(fake.repoChecks.get()).isEqualTo(0)
        assertThat(exporter(settings("x")).export(null)).isEmpty()

        CorruptionState.clear(ctx.filesDir)
        assertThat(sync.push()).isEqualTo(SyncOutcome.Done)
        assertThat(fake.commits).hasSize(1)
    }

    @Test
    fun `A-2 d the watch's workout import and the sleep read refuse while marked`() = runTest {
        val stamps = WriteClock.forDatabase(t.dayClock, t.db)
        val movement = MovementRepository(t.db, t.dayClock, stamps, ChangeWriter(t.db, t.dayClock, stamps))
        val reader = FakeHealthReader().apply {
            granted = setOf(HealthConnectWorkouts.EXERCISE, HealthConnectSleep.SLEEP)
            sessions = listOf(
                HealthReader.ExerciseRead(
                    "a",
                    Instant.parse("2026-11-07T00:10:00Z"),
                    Instant.parse("2026-11-07T00:42:00Z"),
                    RUNNING,
                    0,
                    null,
                ),
            )
        }
        val s = settings("hc").apply {
            setHealthConnectWorkouts(true)
            setHealthConnectSleep(true)
        }
        val workouts = HealthConnectWorkouts(reader, movement, s, t.dayClock)
        val sleep = HealthConnectSleep(reader, s, DeviceLocalStore(tmp.newFolder("local")), t.dayClock)

        assertThat(workouts.importIfEnabled()).isEqualTo(0)
        assertThat(workouts.onForeground()).isEqualTo(0)
        assertThat(sleep.readNow()).isNull()
        assertThat(reader.sessionReads).isEqualTo(0)
        assertThat(reader.sleepReads).isEqualTo(0)
        assertThat(t.db.workoutLogDao().all()).isEmpty()

        CorruptionState.clear(ctx.filesDir)
        assertThat(workouts.importIfEnabled()).isEqualTo(1)
        assertThat(t.db.workoutLogDao().all().map { it.id }).containsExactly("hc-a")
    }

    /** T633 gap (a): the smart scale's weights refuse too — through the T633 seam, no Health Connect client. */
    @Test
    fun `F70_M2 A-2 d the smart scale's weight import refuses while marked - no read, no row`() = runTest {
        val stamps = WriteClock.forDatabase(t.dayClock, t.db)
        val changes = ChangeWriter(t.db, t.dayClock, stamps)
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
        val s = settings("w").apply { setHealthConnectWeight(true) }
        val today = t.dayClock.today()
        val now = t.dayClock.nowMillis()
        var reads = 0
        val hc = HealthConnectWeights(ctx, t.db, weights, s, t.dayClock).apply {
            source = object : HealthConnectWeights.WeightSource {
                override suspend fun granted() = true

                override suspend fun read(days: Long): Map<String, HealthConnectWeights.Reading> {
                    reads++
                    return mapOf(today to HealthConnectWeights.Reading(today, 84.0, now - MINUTE, now - MINUTE))
                }
            }
        }

        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(reads).isEqualTo(0)
        assertThat(t.db.weightEntryDao().all()).isEmpty()

        CorruptionState.clear(ctx.filesDir)
        assertThat(hc.importIfEnabled()).isEqualTo(1)
        assertThat(reads).isEqualTo(1)
        assertThat(t.db.weightEntryDao().all().single().kg).isEqualTo(84.0)
    }

    private companion object {
        const val RUNNING = 56
        const val MINUTE = 60_000L
    }
}
