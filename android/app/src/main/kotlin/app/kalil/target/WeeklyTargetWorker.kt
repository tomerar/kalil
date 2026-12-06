package app.kalil.target

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.notify.NotificationKind
import app.kalil.core.target.AdaptiveResult
import app.kalil.core.target.NotEnoughReason
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.HeldNotice
import app.kalil.widget.num
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/** T072: checks daily, updates once a week (Sunday), then tells the owner in one short notification. */
@HiltWorker
class WeeklyTargetWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val weekly: WeeklyTarget,
        private val coordinator: AlarmCoordinator,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            weekly.runIfDue()?.let { notify(applicationContext, coordinator, it) }
            return Result.success()
        }

        companion object {
            const val CHANNEL = "target"
            private const val UNIQUE = "weekly-target"
            private const val NOTIFICATION_ID = 7100

            fun schedule(context: Context) {
                val request = PeriodicWorkRequestBuilder<WeeklyTargetWorker>(1, TimeUnit.DAYS).build()
                WorkManager.getInstance(
                    context,
                ).enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.KEEP, request)
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(
                        CHANNEL,
                        context.getString(R.string.channel_target),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }

            /**
             * SM-T-06 (T447a): through the gate — quiet hours hold it until they end (saved, survives a reboot),
             * Sick and Break drop it (no kcal numbers while resting).
             */
            suspend fun notify(context: Context, coordinator: AlarmCoordinator, o: WeeklyOutcome): Boolean {
                val (title, text) = message(context, o)
                val open = Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PROGRESS)
                val notice = HeldNotice(NOTIFICATION_ID, CHANNEL, title, text, open.toUri(0))
                return coordinator.notice(NotificationKind.WEEKLY_TARGET, notice)
            }

            /** Supportive, specific copy (Constitution IV): the number, why, and what helps. */
            fun message(context: Context, o: WeeklyOutcome): Pair<String, String> = when (val r = o.result) {
                is AdaptiveResult.NotEnoughData -> context.getString(
                    R.string.weekly_title_same,
                    num(o.entry.targetKcal),
                ) to
                    if (r.reason == NotEnoughReason.EARLY_WEEKS) {
                        context.getString(R.string.reason_early_weeks) // 013 A-8
                    } else if (r.weighIns < 2) {
                        context.getString(R.string.weekly_no_weigh_ins)
                    } else {
                        context.getString(R.string.weekly_not_enough, r.completeDays, r.required)
                    }
                is AdaptiveResult.Updated -> {
                    val title = context.getString(R.string.weekly_title, num(r.targetKcal))
                    val delta = r.targetKcal - o.previousTargetKcal
                    val text = when {
                        r.proposeMaintenance -> context.getString(R.string.weekly_goal_reached)
                        r.regainAlert -> context.getString(R.string.weekly_regain)
                        delta == 0 -> context.getString(R.string.weekly_no_change)
                        else -> context.getString(
                            R.string.weekly_changed,
                            num(r.estimateKcal),
                            (if (delta > 0) "+" else "−") + num(kotlin.math.abs(delta)),
                        )
                    }
                    title to text
                }
            }
        }
    }
