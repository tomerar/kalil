package app.kalil.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.sync.SyncWindow
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.notify.ClaudeNotifier
import app.kalil.sync.SyncOutcome
import app.kalil.sync.SyncService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Push (then pull) or pull only, against kalil-data (T050). */
@HiltWorker
class SyncWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val sync: SyncService,
        private val scheduler: SyncScheduler,
        private val notifier: ClaudeNotifier,
    ) : CoroutineWorker(context, params) {
        @Suppress("TooGenericExceptionCaught") // RR4: a state run's error ends as success so its chained run lives
        override suspend fun doWork(): Result {
            val mode = inputData.getString(MODE) ?: MODE_PULL
            // F1-59 (BUG-093): only a final outcome re-arms the :50 run — a retry is this same run again, and a
            // cancelled one was replaced or stopped (WorkManager runs a stopped one again).
            var final = true
            try {
                val pushed = if (mode == MODE_PULL) SyncOutcome.Done else sync.push()
                val outcome =
                    if (pushed == SyncOutcome.Done || pushed == SyncOutcome.NeedsChoice) sync.pull() else pushed
                notifier.deliver() // new messages, outcomes and the next alarm — also when offline
                val retry = outcome == SyncOutcome.Retry && runAttemptCount < MAX_RETRIES
                final = !retry
                return resultOf(outcome, retry, mode)
            } catch (e: Exception) {
                // Review 2 RR4: a stop (`isStopped`) ends the run as WorkManager asked. Any other error — a
                // CancellationException from inside (a time-out) included — fails a push or pull run as before; a
                // state run turns it into success (F1-14's rule): WorkManager fails the next :50 run chained after a
                // failed one, which ended the chain.
                if (isStopped || mode != MODE_STATE) throw e
                app.kalil.util.KLog.w(TAG, "State run failed", e)
                return Result.success()
            } finally {
                // Keep the :50 chain alive (also after an error). F1-14: chained after this run — REPLACE on its own
                // unique name cancelled (and deleted) the run itself, so the state was never pushed. Review 2 RR4: only
                // a real stop (`isStopped`) skips it — a CancellationException from inside (a time-out) is an error.
                if (mode == MODE_STATE && final && !isStopped) {
                    withContext(NonCancellable) {
                        runCatching { scheduler.scheduleStatePush(ExistingWorkPolicy.APPEND_OR_REPLACE) }
                    }
                }
            }
        }

        private fun resultOf(outcome: SyncOutcome, retry: Boolean, mode: String): Result = when (outcome) {
            SyncOutcome.Retry -> when {
                retry -> Result.retry()
                // F1-14: a failed run would fail the next :50 run chained after it; that one pushes again.
                mode == MODE_STATE -> Result.success()
                else -> Result.failure()
            }
            // Done, not configured, or the owner must act in Settings (token, repo, Restore/Replace).
            else -> Result.success()
        }

        companion object {
            const val MODE = "mode"
            const val MODE_PUSH = "push"
            const val MODE_STATE = "state"
            const val MODE_PULL = "pull"
            const val MAX_RETRIES = 5
            private const val TAG = "KalilSync"
        }
    }

/**
 * Sync triggers (contracts/data-repo-layout.md › Sync schedule): push debounced after any change
 * (held to 07:00 at night), `state/now.json` at :50, pull every 15 min, on app open and after each
 * push. Workers no-op until Settings › Claude sync has a repo and token.
 */
@Singleton
class SyncScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val clock: DayClock,
    ) {
        private val workManager get() = WorkManager.getInstance(context)
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun start(scope: CoroutineScope) {
            val periodic = PeriodicWorkRequestBuilder<SyncWorker>(PULL_MINUTES, TimeUnit.MINUTES)
                .setConstraints(online).setInputData(workDataOf(SyncWorker.MODE to SyncWorker.MODE_PULL)).build()
            workManager.enqueueUniquePeriodicWork(PULL, ExistingPeriodicWorkPolicy.KEEP, periodic)
            scope.launch {
                runCatching { scheduleStatePush(ExistingWorkPolicy.KEEP) }
                db.invalidationTracker.createFlow(*BackupScheduler.REPO_TABLES).drop(1).collect {
                    runCatching {
                        onDataChanged()
                    }.onFailure { app.kalil.util.KLog.w(TAG, "Could not schedule sync", it) }
                }
            }
        }

        suspend fun onDataChanged() {
            // Never block a thread on WorkManager's future (it deadlocked under test); time-boxed.
            val states = kotlinx.coroutines.withTimeoutOrNull(WM_TIMEOUT_MS) {
                workManager.getWorkInfosForUniqueWorkFlow(PUSH).first()
            }.orEmpty().map { it.state }
            if (covered(states)) return // already covered
            val delay = SyncWindow.pushDelayMinutes(minuteNow())
            enqueue(PUSH, SyncWorker.MODE_PUSH, delay.toLong(), ExistingWorkPolicy.APPEND_OR_REPLACE)
        }

        suspend fun scheduleStatePush(policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
            enqueue(STATE, SyncWorker.MODE_STATE, SyncWindow.minutesUntilStatePush(minuteNow()).toLong(), policy)
        }

        /** App open → fresh messages. */
        fun pullNow() = enqueue(OPEN, SyncWorker.MODE_PULL, 0, ExistingWorkPolicy.KEEP)

        /** Settings › "Sync now". */
        fun syncNow() = enqueue(NOW, SyncWorker.MODE_PUSH, 0, ExistingWorkPolicy.REPLACE)

        private suspend fun minuteNow(): Int = clock.stamp().let {
            LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin)
        }

        private fun enqueue(name: String, mode: String, delayMinutes: Long, policy: ExistingWorkPolicy) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .setInputData(workDataOf(SyncWorker.MODE to mode))
                .build()
            workManager.enqueueUniqueWork(name, policy, request)
        }

        companion object {
            private const val WM_TIMEOUT_MS = 5_000L
            private const val TAG = "KalilSync"
            const val PUSH = "sync-push"
            const val STATE = "sync-state"
            const val PULL = "sync-pull"
            const val OPEN = "sync-open"
            const val NOW = "sync-now"
            const val PULL_MINUTES = 15L

            /** SM-D-15: any waiting run in the chain covers this change (APPEND keeps finished ones in the list). */
            fun covered(states: List<WorkInfo.State>): Boolean =
                states.any { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED }
        }
    }
