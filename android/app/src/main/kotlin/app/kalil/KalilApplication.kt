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

    @Inject lateinit var habits: app.kalil.habits.HabitsRepository

    @Inject lateinit var settings: app.kalil.data.settings.SettingsStore

    @Inject lateinit var recognitionRetired: app.kalil.claude.RecognitionRetired

    /** Process-wide scope for observers that live as long as the app (backup trigger). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    @Inject lateinit var backupFolders: app.kalil.backup.BackupFolderFactory

    @Inject lateinit var restoreService: app.kalil.backup.RestoreService

    override fun onCreate() {
        super.onCreate()
        // G6: data from a newer Kalil — touch nothing; MainActivity explains and offers Export.
        if (app.kalil.data.DatabaseVersionGuard.isNewerThanApp(this)) return
        // Hotfix 1.0.1: crash reports → Download/Kalil and <backup folder>/logs on the next start.
        app.kalil.diagnostics.CrashLog.install(this)
        exportCrashReports()
        backupScheduler.start(appScope)
        checkDataOnStart()
        appScope.launch { runCatching { recognitionRetired.run() } } // D-52: no in-app recognition any more
        syncScheduler.start(appScope)
        claudeNotifier.createChannels()
        reminderScheduler.createChannels()
        widgetData.start(this, appScope)
        app.kalil.target.WeeklyTargetWorker.schedule(this)
        app.kalil.coach.WeeklySummaryNotice.createChannel(this)
        app.kalil.coach.WeeklySummaryWorker.schedule(this)
        app.kalil.health.DailyChecksWorker.schedule(this) // R02 token expiry, R04 reliability
        appScope.launch { healthWeights.importIfEnabled() } // smart-scale weigh-ins since last time
        fastingAlarms.createChannel()
        cravingTimer.createChannel()
        movementAlarms.createChannel()
        appScope.launch { runCatching { movementAlarms.rescheduleAll() } }
        appScope.launch {
            runCatching {
                // T445: 1.3's hand-ended fasts are re-encoded once, before any recompute could reopen them.
                runCatching { habits.markLegacyFastsOnce(settings) }
                habits.syncFastLog()
                fastingAlarms.rescheduleAll()
            }
        }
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
        // Some OEMs drop alarms with the process: re-arm on every start.
        appScope.launch { runCatching { reminderScheduler.rescheduleAll() } }
        appScope.launch { runCatching { claudeNotifier.deliver() } }
        // After a restore, every alarm follows the restored settings at once (QA C2-1).
        appScope.launch {
            app.kalil.backup.RestoreService.restoredEvents.collect {
                // Each on its own: one failure never leaves the others unarmed.
                runCatching { reminderScheduler.rescheduleAll() }
                runCatching {
                    habits.syncFastLog()
                    fastingAlarms.rescheduleAll()
                }
                runCatching { movementAlarms.rescheduleAll() }
                runCatching { claudeNotifier.deliver() }
            }
        }
    }

    private fun checkDataOnStart() {
        appScope.launch {
            // G7 / SM-D-11: a restore cut short (process death, lock timeout) finishes before anything else.
            runCatching { restoreService.resumePending() }
            runCatching { backupService.checkIntegrity() } // R05
        }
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
