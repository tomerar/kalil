package app.kalil.target

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.target.AdaptiveResult
import app.kalil.notify.canNotify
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
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            weekly.runIfDue()?.let { notify(applicationContext, it) }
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

            @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
            fun notify(context: Context, o: WeeklyOutcome) {
                if (!canNotify(context)) return
                val (title, text) = message(context, o)
                val open = PendingIntent.getActivity(
                    context,
                    NOTIFICATION_ID,
                    Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PROGRESS).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    ),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                val n = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                    .setContentTitle(
                        title,
                    ).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setContentIntent(open).setAutoCancel(true).build()
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
            }

            /** Supportive, specific copy (Constitution IV): the number, why, and what helps. */
            fun message(context: Context, o: WeeklyOutcome): Pair<String, String> = when (val r = o.result) {
                is AdaptiveResult.NotEnoughData -> context.getString(
                    R.string.weekly_title_same,
                    num(o.entry.targetKcal),
                ) to
                    if (r.weighIns < 2) {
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
