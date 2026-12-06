package app.kalil.qa

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.backup.BackupService
import app.kalil.data.secrets.SecretStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
import app.kalil.notify.ClaudeNotifier
import app.kalil.sync.DataRepoExporter
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.SyncService
import app.kalil.work.SyncScheduler
import app.kalil.work.SyncWorker
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * F1-14 (H5-1, data-repo-layout › Sync schedule: `state/now.json` at :50): the STATE run re-arms the next :50 run
 * first, under its own unique name. With REPLACE that cancelled the run itself — the state was never pushed and the
 * worker ended CANCELLED. The run must finish (SUCCEEDED) and leave the next :50 run waiting.
 */
@RunWith(AndroidJUnit4::class)
class F114StatePushChainTest : FlowTest() {
    @get:Rule val tmp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After fun stop() = scope.cancel()

    /** The production sync stack with no repo set up: push and pull are no-ops, the worker runs end to end. */
    private fun service(offline: Boolean = false, cancelledInside: Boolean = false): SyncService {
        AeadConfig.register()
        @Suppress("DEPRECATION") // as F07ClaudeFlowTest
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val dir = tmp.newFolder()
        val secrets = SecretStore(
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = scope) {
                File(dir, "k.preferences_pb")
            },
            aead,
        )
        val settings = settings(scope)
        val local = testLocal()
        val exporter = DataRepoExporter(
            t.db,
            food,
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        if (cancelledInside) {
            // RR4: a time-out inside the run (a CancellationException) while the worker itself was never stopped.
            val timedOut = GitHubClientFactory { _, _ -> throw kotlinx.coroutines.CancellationException("timed out") }
            runBlocking {
                secrets.set(app.kalil.data.secrets.SecretKey.GITHUB_TOKEN, "t0k")
                settings.setDataRepo("o/r")
                local.adopt("o/r")
            }
            return SyncService(t.db, exporter, settings, secrets, t.dayClock, timedOut, emptySet(), local)
        }
        if (!offline) {
            val noRepo = GitHubClientFactory { _, _ -> error("no repo") }
            return SyncService(t.db, exporter, settings, secrets, t.dayClock, noRepo, emptySet(), local)
        }
        // A configured repo that can't be reached (nothing listens there): every push and pull asks to retry.
        val unreachable = GitHubClientFactory { token, repo ->
            app.kalil.sync.GitHubClient(okhttp3.OkHttpClient(), token, repo, baseUrl = "http://127.0.0.1:9/")
        }
        runBlocking {
            secrets.set(app.kalil.data.secrets.SecretKey.GITHUB_TOKEN, "t0k")
            settings.setDataRepo("o/r")
            local.adopt("o/r")
        }
        return SyncService(t.db, exporter, settings, secrets, t.dayClock, unreachable, emptySet(), local)
    }

    private fun until(what: () -> Any?, check: () -> Boolean) {
        val end = System.currentTimeMillis() + WAIT_MS
        while (!check() && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertWithMessage("${what()}").that(check()).isTrue()
    }

    @Test
    fun `F1-14 the 50-minute state run finishes and the next one waits`() = stateRun(offline = false)

    @Test
    fun `BUG-093 R3 a state run that will retry adds no second run to the chain`() = stateRun(offline = true)

    @Test
    fun `RR4 a state run ended by a cancellation from inside, not a stop, still re-arms the next run`() =
        stateRun(offline = false, cancelledInside = true)

    private fun stateRun(offline: Boolean, cancelledInside: Boolean = false) {
        val scheduler = SyncScheduler(ctx, t.db, t.dayClock)
        val sync = service(offline, cancelledInside)
        val notifier = ClaudeNotifier(ctx, t.db, settings(scope), t.dayClock)
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker = SyncWorker(appContext, workerParameters, sync, scheduler, notifier)
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            ctx,
            Configuration.Builder().setWorkerFactory(factory).setExecutor(SynchronousExecutor()).build(),
        )
        val wm = WorkManager.getInstance(ctx)
        val driver = WorkManagerTestInitHelper.getTestDriver(ctx)!!

        fun chain() = wm.getWorkInfosForUniqueWork(SyncScheduler.STATE).get()

        runBlocking { scheduler.scheduleStatePush() }
        val first = chain().single()
        driver.setAllConstraintsMet(first.id)
        driver.setInitialDelayMet(first.id) // :50 — it runs

        // null = replaced and deleted while it ran (its push never happened)

        fun firstState() = wm.getWorkInfoById(first.id).get()?.state
        if (offline) {
            // WorkManager runs it again later (backoff): the same run, still the chain's only one.
            until({ chain() }) { wm.getWorkInfoById(first.id).get()?.runAttemptCount == 1 }
            Thread.sleep(POLL_MS * 10)
            assertThat(firstState()).isEqualTo(WorkInfo.State.ENQUEUED)
            assertThat(chain().map { it.id }).containsExactly(first.id)
            return
        }
        until({ chain() }) { firstState()?.isFinished != false }
        if (!cancelledInside) assertThat(firstState()).isEqualTo(WorkInfo.State.SUCCEEDED)
        until({ chain() }) { chain().any { it.id != first.id && !it.state.isFinished } }
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val POLL_MS = 20L
    }
}
