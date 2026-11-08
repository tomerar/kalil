package app.kalil.health

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kalil.R
import app.kalil.core.health.DailyChecks
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.notify.ReminderLog
import app.kalil.notify.canNotify
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** T110 daily self-checks: GitHub token expiry (R02) and, on Sundays, reminder reliability (R04). */
class SelfChecks
    @Inject
    constructor(
        @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val clock: DayClock,
        private val reminders: app.kalil.notify.ReminderRepository,
    ) {
        private var quiet = false

        suspend fun run() {
            // Quiet hours: no notification and the token reminder isn't marked sent (next run delivers it);
            // the weekly bookkeeping still runs (QA C4-1, review).
            val minute = clock.stamp().let {
                app.kalil.core.logicalday.LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin)
            }
            quiet = reminders.quietHours().contains(minute)
            val today = LocalDate.parse(clock.stamp().logicalDay)
            val s = settings.current()
            val expiry = s.tokenExpiresOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (s.dataRepo != null && expiry != null) {
                DailyChecks.tokenReminder(expiry, today, s.tokenReminderSent)?.let { threshold ->
                    // The real days left in the text, not the threshold (QA C4-2).
                    val posted = post(
                        TOKEN_ID,
                        R.string.check_token_title,
                        tokenText(java.time.temporal.ChronoUnit.DAYS.between(today, expiry).toInt()),
                    )
                    if (posted) settings.setTokenReminderSent(threshold)
                }
            }
            // R19: a monthly restore drill keeps the backups honest (a backup you never restored is a hope).
            if (today.dayOfMonth == 1 && s.onboardingDone) {
                post(DRILL_ID, R.string.check_drill_title, context.getString(R.string.check_drill_text))
            }
            if (today.dayOfWeek == DayOfWeek.SUNDAY) {
                val (fired, missed) = ReminderLog.week(context)
                if (DailyChecks.reliabilityAlert(fired, missed)) {
                    post(
                        RELIABILITY_ID,
                        R.string.check_reliability_title,
                        context.getString(R.string.check_reliability_text),
                    )
                }
                ReminderLog.resetWeek(context)
            }
        }

        private fun tokenText(left: Int) = if (left <= 0) {
            context.getString(R.string.check_token_expired)
        } else {
            context.resources.getQuantityString(R.plurals.check_token_days, left, left)
        }

        @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
        private fun post(id: Int, title: Int, text: String): Boolean {
            // Each check opens the Settings section that fixes it (U-S-02, U-S-12).
            val section = when (id) {
                TOKEN_ID -> app.kalil.ui.navigation.SettingsSection.CLAUDE
                RELIABILITY_ID -> app.kalil.ui.navigation.SettingsSection.REMINDERS
                else -> app.kalil.ui.navigation.SettingsSection.BACKUP
            }
            if (quiet || !canNotify(context)) return false
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.channel_checks),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
            val open = PendingIntent.getActivity(
                context,
                id,
                app.kalil.ui.navigation.SettingsLinks.intent(context, section),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val n = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                .setContentTitle(context.getString(title)).setContentText(text)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(text),
                ).setContentIntent(open).setAutoCancel(true).build()
            NotificationManagerCompat.from(context).notify(id, n)
            return true
        }

        companion object {
            const val CHANNEL = "checks"
            private const val TOKEN_ID = 7950
            private const val RELIABILITY_ID = 7951
            private const val DRILL_ID = 7952
        }
    }

@HiltWorker
class DailyChecksWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val checks: SelfChecks,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            checks.run()
            return Result.success()
        }

        companion object {
            private const val UNIQUE = "daily-checks-v2" // v2: anchored to 10:00
            private const val OLD_UNIQUE = "daily-checks"
            private const val RUN_HOUR = 10

            /** Daily at about 10:00 local time — never at the hour the app happened to be installed. */
            fun schedule(context: Context) {
                val now = java.time.ZonedDateTime.now()
                var next = now.toLocalDate().atTime(RUN_HOUR, 0).atZone(now.zone)
                if (!next.isAfter(now)) next = next.plusDays(1)
                val delay = java.time.Duration.between(now, next).toMinutes()
                val request = PeriodicWorkRequestBuilder<DailyChecksWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(delay, TimeUnit.MINUTES).build()
                val wm = WorkManager.getInstance(context)
                wm.cancelUniqueWork(OLD_UNIQUE) // the unanchored v1 job
                wm.enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }
    }
