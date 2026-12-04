package app.kalil.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.kalil.data.KalilDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backup triggers (FR-010): a run ≤ 15 min after any DB change, plus once a day.
 * A pending run is never pushed back by later changes (no starvation under continuous edits);
 * a change during a running backup appends one more run.
 */
@Singleton
class BackupScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
    ) {
        private val workManager get() = WorkManager.getInstance(context)

        fun start(scope: CoroutineScope) {
            scheduleDaily()
            scope.launch {
                // Skip the initial emission: only real changes schedule a backup.
                db.invalidationTracker.createFlow(*TABLES).drop(1).collect {
                    // Never let one failure kill the trigger (or the app): the daily run still covers.
                    runCatching {
                        onDataChanged()
                    }.onFailure { app.kalil.util.KLog.w(TAG, "Could not schedule backup", it) }
                }
            }
        }

        fun scheduleDaily() {
            val daily = PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS).build()
            workManager.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, daily)
        }

        /** Called on every DB change. */
        suspend fun onDataChanged() {
            // Never block a thread on WorkManager's future (it deadlocked under test); time-boxed.
            val states = kotlinx.coroutines.withTimeoutOrNull(WM_TIMEOUT_MS) {
                workManager.getWorkInfosForUniqueWorkFlow(DEBOUNCED).first()
            }.orEmpty().map { it.state }
            if (SyncScheduler.covered(states)) return // already covered (SM-D-15: any run in the chain)
            val request = OneTimeWorkRequestBuilder<BackupWorker>()
                .setInitialDelay(DEBOUNCE_MINUTES, TimeUnit.MINUTES)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            // Running → append one more run after it; finished/none → start a fresh chain.
            workManager.enqueueUniqueWork(DEBOUNCED, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        /** "Back up now" from Settings. */
        fun runNow() {
            workManager.enqueueUniqueWork(
                NOW,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<BackupWorker>().build(),
            )
        }

        companion object {
            private const val TAG = "KalilBackup"
            const val DEBOUNCED = "backup-debounced"
            const val DAILY = "backup-daily"
            const val NOW = "backup-now"
            const val DEBOUNCE_MINUTES = 15L
            private const val WM_TIMEOUT_MS = 5_000L

            /** The tables the data repo carries (scope REPO): the sync push watches only these (FR-RX52). */
            val REPO_TABLES = arrayOf(
                "profile",
                "fasting_config",
                "food_entry",
                "food_item",
                "library_food",
                "water_entry",
                "weight_entry",
                "target_history",
                "meal_window",
                "workout_plan",
                "workout_log",
                "micro_exercise",
                "micro_workout_log",
                "step_day",
                "reminder_config",
                "check_in",
                "day_status",
                "fast_log",
                "claude_message",
                "weekly_summary",
                "coach_note",
                "life_mode",
                "weekly_story",
            )

            /**
             * Every table whose change must trigger a backup. The folder backup is FULL: it also carries the
             * medication module's tables (009, A-13).
             */
            val TABLES = REPO_TABLES + app.kalil.data.entity.MedTables.ALL

            /** 011 FR-H45: tables that never reach a backup, so a change to them never schedules one. */
            val DEVICE_ONLY = arrayOf("change_journal")
        }
    }
