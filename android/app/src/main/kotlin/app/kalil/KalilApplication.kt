package app.kalil

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.kalil.notify.ClaudeNotifier
import app.kalil.work.BackupScheduler
import app.kalil.work.SyncScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class KalilApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var backupScheduler: BackupScheduler

    @Inject lateinit var backupService: app.kalil.backup.BackupService

    @Inject lateinit var syncScheduler: SyncScheduler

    @Inject lateinit var claudeNotifier: ClaudeNotifier

    @Inject lateinit var reminderScheduler: app.kalil.notify.ReminderScheduler

    @Inject lateinit var widgetData: app.kalil.widget.WidgetData

    @Inject lateinit var healthWeights: app.kalil.health.HealthConnectWeights

    @Inject lateinit var movementAlarms: app.kalil.movement.MovementAlarms

    @Inject lateinit var fastingAlarms: app.kalil.habits.FastingAlarms

    @Inject lateinit var cravingTimer: app.kalil.habits.CravingTimer

    @Inject lateinit var alarms: app.kalil.notify.AlarmCoordinator

    @Inject lateinit var habits: app.kalil.habits.HabitsRepository

    @Inject lateinit var settings: app.kalil.data.settings.SettingsStore

    @Inject lateinit var recognitionRetired: app.kalil.claude.RecognitionRetired

    @Inject lateinit var handoffPhotos: app.kalil.food.HandoffPhotos

    /** Process-wide scope for observers that live as long as the app (backup trigger). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    @Inject lateinit var backupFolders: app.kalil.backup.BackupFolderFactory

    @Inject lateinit var restoreService: app.kalil.backup.RestoreService

    @Inject lateinit var medModule: app.kalil.med.ModuleState

    @Inject lateinit var deviceLocal: app.kalil.data.local.DeviceLocalStore

    override fun onCreate() {
        super.onCreate()
        // G6: data from a newer Kalil — touch nothing; MainActivity explains and offers Export. T634 PT-15/R-6: one
        // read-only open of the file answers both "newer" and "damaged".
        val onDisk = app.kalil.data.DatabaseVersionGuard.probe(this)
        if (onDisk.newerThanApp) return
        // 009 R7: the module texts a crash report masks, read synchronously before anything can crash.
        app.kalil.med.MedNames.attach(java.io.File(noBackupFilesDir, app.kalil.med.MedNames.FILE))
        // 010 T593 (D-93): crash reports stay in the app (About › share) and go to <backup folder>/logs.
        app.kalil.diagnostics.CrashLog.install(this)
        // 012 A-2: a damaged database — the file is moved aside off the main thread (R71) and nothing below starts;
        // MainActivity shows the recovery screen. After a restore or a confirmed start over, [start].
        val corruption = app.kalil.data.corrupt.CorruptionState
        corruption.attach(filesDir)
        if (onDisk.damaged) {
            corruption.flag(filesDir)
            appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                corruption.moveAside(filesDir, getDatabasePath(app.kalil.data.KalilDatabase.NAME))
            }
        }
        if (corruption.marked(filesDir)) return
        start()
    }

    private val started = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Everything that reads or writes the database at start — once per process. 012 A-2 (f): MainActivity also calls it
     * when the damage marker was cleared (restore or start over) in a process that started nothing yet.
     */
    internal fun start() {
        if (!started.compareAndSet(false, true)) return
        exportCrashReports()
        // R2-02: a restore cut short resumes FIRST; every startup writer below waits for it (the Replace re-checks
        // under its own transaction anyway, so a writer that is not gated here is held, never wiped).
        val resumed = checkDataOnStart()
        backupScheduler.start(appScope)
        appScope.launch {
            resumed.join()
            runCatching { recognitionRetired.run() } // D-52: no in-app recognition any more
        }
        // 010 A-16: photo sharing is off for new installs; one that already syncs keeps it on (once per install).
        // T596 L2: the sync scheduler starts only after the pin, so no first push reads the setting before it.
        appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            startSyncAfterPhotoPin({ settings.pinPhotoDefault(deviceLocal) }) { syncScheduler.start(appScope) }
        }
        // 005 T471 (A-14): Snap and C-10 photos older than 24 h leave cache/capture — off the main thread.
        appScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { handoffPhotos.sweep() } }
        createChannels()
        app.kalil.ui.closeday.SnapShortcut.publish(this) // 008 A-7: „צלם ארוחה“ on the launcher icon
        widgetData.start(this, appScope)
        app.kalil.target.WeeklyTargetWorker.schedule(this)
        app.kalil.coach.WeeklySummaryWorker.schedule(this)
        app.kalil.health.DailyChecksWorker.schedule(this) // R02 token expiry, R04 reliability
        appScope.launch {
            resumed.join()
            healthWeights.importIfEnabled() // smart-scale weigh-ins since last time
        }
        // 009 A-5/A-7: the medication channel exists exactly while the module is on; crash reports mask its names.
        medModule.start(appScope)
        appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { app.kalil.med.SummaryFiles.sweep(this@KalilApplication, System.currentTimeMillis()) }
        }
        // T446b: data changes that can move a reminder re-arm after their commit (one coordinator, B5).
        alarms.start(appScope)
        rearmAfter(resumed)
        // Widgets follow the chosen theme and contrast at once, not at the next 30-min update (review).
        appScope.launch {
            settings.appearanceFlow.distinctUntilChanged().drop(1).collect {
                runCatching { app.kalil.widget.Widgets.updateAll(this@KalilApplication) }
            }
        }
        // The ongoing fast notification follows the fast log at once: End fast in Today, a meal (review).
        appScope.launch {
            habits.observeFastLog().distinctUntilChanged().drop(1).collect {
                runCatching { fastingAlarms.onOngoing(null) }
            }
        }
        // A life mode change (FR-D09) applies at once: the fast notification and widgets follow it.
        appScope.launch {
            habits.lifeModes.observePeriods().distinctUntilChanged().drop(1).collect {
                runCatching { fastingAlarms.onOngoing(null) }
                runCatching { app.kalil.widget.Widgets.updateAll(this@KalilApplication) }
            }
        }
        // After a restore, every alarm follows the restored settings at once (QA C2-1, T446c): one recompute.
        appScope.launch {
            app.kalil.backup.RestoreService.restoredEvents.collect {
                runCatching { habits.syncFastLog() }
                runCatching { fastingAlarms.rescheduleAll() } // the ongoing notification + one recompute
                runCatching { claudeNotifier.deliver() }
            }
        }
    }

    /** After the startup resume (R2-02): the fast log, then every alarm from saved state. */
    private fun rearmAfter(resumed: kotlinx.coroutines.Job) {
        appScope.launch {
            resumed.join()
            runCatching {
                // T445: 1.3's hand-ended fasts are re-encoded once, before any recompute could reopen them.
                runCatching { habits.markLegacyFastsOnce(settings) }
                habits.syncFastLog()
                fastingAlarms.rescheduleAll()
            }
            // Some OEMs drop alarms with the process: everything is re-armed from saved state on every start.
            runCatching { claudeNotifier.deliver() }
        }
    }

    private fun checkDataOnStart(): kotlinx.coroutines.Job =
        appScope.launch {
            // G7 / SM-D-11: a restore cut short (process death, lock timeout) finishes before anything else.
            runCatching { restoreService.resumePending() }
            runCatching { backupService.checkIntegrity() } // R05
        }

    /** The app's notification channels (the medication one follows the module: ModuleState). */
    private fun createChannels() {
        claudeNotifier.createChannels()
        reminderScheduler.createChannels()
        app.kalil.coach.WeeklySummaryNotice.createChannel(this)
        fastingAlarms.createChannel()
        cravingTimer.createChannel()
        movementAlarms.createChannel()
    }

    private fun exportCrashReports() {
        appScope.launch {
            runCatching {
                val uri = settings.current().backupFolderUri
                val folder = uri?.let { runCatching { backupFolders.open(it) }.getOrNull() }
                app.kalil.diagnostics.CrashLog.exportPending(this@KalilApplication, folder)
            }
        }
    }
}

/** T596 L2 (010 A-16): pin the photo-sharing default first, then start sync; a failed pin never blocks sync. */
internal suspend fun startSyncAfterPhotoPin(pin: suspend () -> Unit, startSync: () -> Unit) {
    runCatching { pin() }
    startSync()
}
