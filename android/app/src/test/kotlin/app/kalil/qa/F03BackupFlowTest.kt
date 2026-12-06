package app.kalil.qa

import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.BackoffPolicy
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.WorkManagerImpl
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.backup.BackupErrorCode
import app.kalil.backup.BackupFolder
import app.kalil.backup.BackupOutcome
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.backup.FileBackupFolder
import app.kalil.backup.FolderBackupWriter
import app.kalil.backup.RestoreService
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.ui.settings.BackupSettingsViewModel
import app.kalil.ui.today.TodayViewModel
import app.kalil.ui.today.stopViewModels
import app.kalil.ui.today.todayViewModel
import app.kalil.work.BackupScheduler
import app.kalil.work.BackupWorker
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

/**
 * F03 Continuous backup (qa-flows.md): DB change → debounced worker → folder (latest + daily),
 * through the real scheduler, worker, service and writer. Failures are injected at the folder.
 */
@RunWith(AndroidJUnit4::class)
class F03BackupFlowTest : FlowTest() {
    @get:Rule val tmp = TemporaryFolder()

    private val root by lazy { tmp.newFolder("Kalil") }

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    private val made = mutableListOf<TodayViewModel>()

    @After fun reset() {
        stopViewModels(made)
        Dispatchers.resetMain()
    }

    /** A folder whose disk can fill up (partial write, then ENOSPC) or silently corrupt what it stores. */
    private class FlakyFolder(private val real: BackupFolder) : BackupFolder by real {
        var full = false
        var corrupting = false

        override fun write(path: String, bytes: ByteArray) {
            when {
                full -> {
                    real.write(path, bytes.copyOf(bytes.size / 2))
                    throw IOException("ENOSPC: No space left on device")
                }
                corrupting -> real.write(path, String(bytes).replace("Toast", "Roast").toByteArray())
                else -> real.write(path, bytes)
            }
        }
    }

    private suspend fun TestScope.service(folder: (String) -> BackupFolder): Pair<BackupService, SettingsStore> {
        val s = settings(backgroundScope)
        s.setBackupFolder("content://kalil")
        return BackupService(ctx, t.db, t.clock, t.dayClock, s, testLocal()) { folder(it) } to s
    }

    private fun latest() = File(root, OWN_LATEST)

    private fun dailies() = File(root, FolderBackupWriter.DAILY_DIR).list().orEmpty().sorted()

    private suspend fun <T> realTime(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { block() } }

    private fun workerFactory(service: BackupService) = object : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String, params: WorkerParameters) =
            BackupWorker(appContext, params, service)
    }

    @Test
    fun `F03_G1 a change is backed up within the debounce - latest and daily copy written, 14 dailies kept`() =
        runTest {
            val (service, _) = service { FileBackupFolder(root) }
            WorkManagerTestInitHelper.initializeTestWorkManager(
                ctx,
                Configuration.Builder().setExecutor(SynchronousExecutor())
                    .setWorkerFactory(workerFactory(service)).build(),
            )
            val wm = WorkManager.getInstance(ctx)
            val trigger = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            var logged = 0
            try {
                BackupScheduler(ctx, t.db).start(trigger) // also arms the daily run
                val pending = realTime {
                    var infos = wm.getWorkInfosForUniqueWork(BackupScheduler.DEBOUNCED).get()
                    while (infos.isEmpty()) {
                        logMeal("Toast ${logged++}") // the owner keeps logging
                        delay(POLL_MS)
                        infos = wm.getWorkInfosForUniqueWork(BackupScheduler.DEBOUNCED).get()
                    }
                    infos.single()
                }
                assertThat(pending.initialDelayMillis).isAtMost(BackupScheduler.DEBOUNCE_MINUTES * MINUTE)
                WorkManagerTestInitHelper.getTestDriver(ctx)!!.setInitialDelayMet(pending.id) // 15 min later
                realTime {
                    while (!wm.getWorkInfoById(pending.id).get()!!.state.isFinished) delay(POLL_MS)
                }
                assertThat(wm.getWorkInfoById(pending.id).get()!!.state).isEqualTo(WorkInfo.State.SUCCEEDED)
            } finally {
                trigger.cancel()
            }
            // The debounced run saw every change made before it.
            val written = service.serializer().parse(latest().readText())
            assertThat(written.data.foodItems.map { it.name }).containsAtLeastElementsIn(
                (0 until logged).map { "Toast $it" },
            )
            assertThat(dailies()).containsExactly("$OWN-2026-11-07.json")
            assertThat(File(root, "daily/$OWN-2026-11-07.json").readText()).isEqualTo(latest().readText())

            repeat(DAYS) {
                t.advance(DAY)
                assertThat(service.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
            }
            assertThat(dailies()).hasSize(FolderBackupWriter.KEEP_DAILY)
            assertThat(dailies().last()).isEqualTo("$OWN-2026-11-27.json")
        }

    @Test
    fun `F03_B1 folder permission revoked - Today banner, app keeps working, re-pick clears the banner`() = runTest {
        var revoked = true
        val (service, s) = service { uri ->
            if (revoked || uri != "content://re-picked") throw SecurityException("Permission Denial")
            FileBackupFolder(root)
        }
        // The real banner: Today's `backupBroken` (no folder, a failed write, or a stale backup — R06).
        val banner = todayViewModel(t, s).also { made += it }
        logMeal("Before")
        assertThat(service.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_UNAVAILABLE))
        assertThat(realTime { banner.state.first { it.backupBroken }.backupBroken }).isTrue()

        logMeal("While broken") // logging is never blocked by a broken backup
        assertThat(t.db.foodEntryDao().all()).hasSize(2)

        revoked = false // the owner taps Fix → Settings › Backups → picks the folder again
        val settingsVm = BackupSettingsViewModel(
            ctx,
            s,
            service,
            RestoreService(t.db, service, s, { FileBackupFolder(root) }, t.clock),
            t.dayClock,
            app.kalil.med.testModuleState(ctx, t),
            t.db,
        )
        settingsVm.folderPicked(Uri.parse("content://re-picked"))
        assertThat(realTime { banner.state.first { !it.backupBroken }.backupBroken }).isFalse()
        val parsed = service.serializer().parse(latest().readText())
        assertThat(parsed.data.foodEntries).hasSize(2)
    }

    /**
     * F03 M1 (added 1.9.1 finish): changes made while the folder is revoked — a meal logged and an older one deleted —
     * all reach the next backup after he picks the folder again; nothing in between is lost, the banner clears.
     */
    @Test
    fun `F03_M1 changes made while the folder is revoked reach the next backup after the re-pick`() = runTest {
        var revoked = true
        val (service, s) = service { uri ->
            if (revoked || uri != "content://re-picked") throw SecurityException("Permission Denial")
            FileBackupFolder(root)
        }
        val banner = todayViewModel(t, s).also { made += it }
        val before = logMeal("Before")
        assertThat(service.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_UNAVAILABLE))
        assertThat(realTime { banner.state.first { it.backupBroken }.backupBroken }).isTrue()
        val soup = logMeal("Soup") // logged while the banner shows
        assertThat(food.softDelete(before)).isTrue() // and an older meal deleted
        revoked = false
        val settingsVm = BackupSettingsViewModel(
            ctx,
            s,
            service,
            RestoreService(t.db, service, s, { FileBackupFolder(root) }, t.clock),
            t.dayClock,
            app.kalil.med.testModuleState(ctx, t),
            t.db,
        )
        settingsVm.folderPicked(Uri.parse("content://re-picked"))
        assertThat(realTime { banner.state.first { !it.backupBroken }.backupBroken }).isFalse()
        val parsed = service.serializer().parse(latest().readText()).data
        val entries = parsed.foodEntries.associateBy { it.id }
        assertThat(entries.keys).containsExactly(before, soup)
        assertThat(entries.getValue(soup).deletedAt).isNull()
        assertThat(entries.getValue(before).deletedAt).isNotNull() // the delete is in the backup too
        assertThat(parsed.foodItems.filter { it.entryId == soup }.map { it.name }).containsExactly("Soup")
    }

    @Test
    fun `F03_B2 storage full - worker retries with backoff, banner shown, good latest never replaced`() = runTest {
        val folder = FlakyFolder(FileBackupFolder(root))
        val (service, s) = service { folder }
        logMeal("Toast")
        assertThat(service.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        val good = latest().readBytes()

        logMeal("Second meal")
        folder.full = true
        assertThat(service.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_UNAVAILABLE))
        assertThat(latest().readBytes()).isEqualTo(good) // the half-written file never replaced it
        assertThat(s.current().lastBackupError).isEqualTo(BackupErrorCode.FOLDER_UNAVAILABLE.name) // banner
        val scan = FolderBackupWriter(folder, FolderBackupWriter.inspector(service.serializer())).scan()
        assertThat((scan as FolderBackupWriter.Scan.Found).path).isEqualTo(OWN_LATEST)

        // The worker asks WorkManager to retry (exponential backoff), then gives up after a few tries.
        fun worker(attempt: Int) = TestListenableWorkerBuilder<BackupWorker>(ctx)
            .setWorkerFactory(workerFactory(service)).setRunAttemptCount(attempt).build()
        assertThat(worker(0).doWork()).isEqualTo(ListenableWorker.Result.retry())
        assertThat(worker(BackupWorker.MAX_RETRIES).doWork()).isEqualTo(ListenableWorker.Result.failure())
        WorkManagerTestInitHelper.initializeTestWorkManager(
            ctx,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        BackupScheduler(ctx, t.db).onDataChanged()
        val id = WorkManager.getInstance(ctx).getWorkInfosForUniqueWork(BackupScheduler.DEBOUNCED).get().single().id
        val spec = WorkManagerImpl.getInstance(ctx).workDatabase.workSpecDao().getWorkSpec(id.toString())!!
        assertThat(spec.backoffPolicy).isEqualTo(BackoffPolicy.EXPONENTIAL)

        folder.full = false // space freed: the next run succeeds and the banner clears
        assertThat(service.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(s.current().lastBackupError).isNull()
        assertThat(service.serializer().parse(latest().readText()).data.foodEntries).hasSize(2)
    }

    @Test
    fun `SM-D-08 a paused or newer-format backup is not retried forever - he acts first`() = runTest {
        val (service, _) = service { FileBackupFolder(root) }
        app.kalil.qa.Personas.seed(t.db, app.kalil.qa.Personas.Persona.STEADY_30)
        assertThat(service.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        t.db.foodItemDao().clear()
        t.db.foodEntryDao().clear()
        val worker = TestListenableWorkerBuilder<BackupWorker>(ctx).setWorkerFactory(workerFactory(service)).build()
        assertThat(service.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED))
        assertThat(worker.doWork()).isEqualTo(ListenableWorker.Result.success()) // no retry loop
    }

    @Test
    fun `F03_E1 day rollover at 04_00 - a new daily file, pruning keeps exactly 14`() = runTest {
        val (service, _) = service { FileBackupFolder(root) }
        t.advance(14 * HOUR + 59 * MINUTE) // 2026-11-08 03:59 Bangkok: still the logical day 11-07
        logMeal("Late snack")
        service.backUpToFolder()
        assertThat(dailies()).containsExactly("$OWN-2026-11-07.json")
        t.advance(MINUTE) // 04:00 → day 11-08
        logMeal("Breakfast")
        service.backUpToFolder()
        assertThat(dailies()).containsExactly("$OWN-2026-11-07.json", "$OWN-2026-11-08.json")
        repeat(DAYS) {
            t.advance(DAY)
            service.backUpToFolder()
        }
        assertThat(dailies()).hasSize(FolderBackupWriter.KEEP_DAILY)
        assertThat(dailies().first()).isEqualTo("$OWN-2026-11-15.json")
        assertThat(dailies().last()).isEqualTo("$OWN-2026-11-28.json")
    }

    @Test
    fun `F03_I1 app killed during a write - torn tmp file ignored, previous latest intact and used`() = runTest {
        val (service, _) = service { FileBackupFolder(root) }
        BackupSeed.seed(t.db)
        service.backUpToFolder()
        val good = latest().readText()
        logMeal("Unsaved")
        val next = service.exportJson()
        File(root, OWN_TMP).writeText(next.take(next.length / 2)) // killed mid-write

        val writer = FolderBackupWriter(FileBackupFolder(root), FolderBackupWriter.inspector(service.serializer()))
        val scan = writer.scan() as FolderBackupWriter.Scan.Found
        assertThat(scan.path).isEqualTo(OWN_LATEST)
        assertThat(scan.json).isEqualTo(good)
        assertThat(scan.corruptLatest).isFalse()

        // Killed between "delete latest" and "rename tmp": the complete tmp is the backup.
        latest().delete()
        File(root, OWN_TMP).writeText(next)
        assertThat((writer.scan() as FolderBackupWriter.Scan.Found).path).isEqualTo(OWN_TMP)

        // Next launch: the backup runs again and leaves a clean folder.
        assertThat(service.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(File(root, OWN_TMP).exists()).isFalse()
        assertThat(service.serializer().parse(latest().readText()).data.foodItems.map { it.name }).contains("Unsaved")
    }

    @Test
    fun `F03_R1 atomicity - a backup that fails verification never replaces kalil-latest`() = runTest {
        val folder = FlakyFolder(FileBackupFolder(root))
        val (service, s) = service { folder }
        logMeal("Toast")
        service.backUpToFolder()
        val good = latest().readBytes()
        val goodDailies = dailies().associateWith { File(root, "daily/$it").readBytes().toList() }

        logMeal("Toast again")
        folder.corrupting = true // the stored bytes differ from what Kalil wrote (checksum would fail)
        assertThat(service.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.VERIFY_FAILED))
        assertThat(latest().readBytes()).isEqualTo(good)
        assertThat(dailies().associateWith { File(root, "daily/$it").readBytes().toList() }).isEqualTo(goodDailies)
        assertThat(s.current().lastBackupError).isEqualTo(BackupErrorCode.VERIFY_FAILED.name)
        service.serializer().parse(String(good)) // still a valid, checksum-verified backup
    }

    private companion object {
        /** G2: this app's own file names (unit tests run as the debug app). */
        val OWN = FolderBackupWriter.baseFor(app.kalil.BuildConfig.APPLICATION_ID)
        val OWN_LATEST = "$OWN-latest.json"
        val OWN_TMP = "$OWN_LATEST.tmp"

        const val WAIT_MS = 10_000L
        const val POLL_MS = 50L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
        const val DAYS = 20
    }
}
