package app.kalil.health

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.kalil.R
import app.kalil.core.health.DailyChecks
import app.kalil.core.notify.NotificationKind
import app.kalil.core.notify.ReminderReliability
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.notify.AlarmCoordinator
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * T110 daily self-checks: GitHub token expiry (R02), the monthly restore drill (R19) and reminder reliability (R04).
 * Every notice goes through the gate (T447a): in quiet hours it isn't posted and nothing is marked sent, so the next
 * run delivers it.
 */
class SelfChecks
    @Inject
    constructor(
        @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val clock: DayClock,
        reminders: app.kalil.notify.ReminderRepository,
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, reminders.database, clock),
    ) {
        suspend fun run() {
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
            reliability()
        }

        /**
         * SM-T-12: reliability over a rolling 7 days (ReminderReliability) — no counters, so a check held by quiet
         * hours or a missed Sunday resets nothing, and an alarm missed while the phone was off isn't counted. At most
         * one alert a week, and the week starts only once it was really posted.
         */
        private suspend fun reliability() {
            val now = clock.nowMillis()
            val ledger = coordinator.ledger.read()
            val weekPassed = ledger.lastReliabilityAlertAt?.let { now - it >= WEEK_MILLIS } ?: true
            if (!weekPassed || !ReminderReliability.alert(ledger.outcomes(), now, ledger.lastBootAt)) return
            val text = context.getString(R.string.check_reliability_text)
            if (post(RELIABILITY_ID, R.string.check_reliability_title, text)) {
                coordinator.ledger.update { it.copy(lastReliabilityAlertAt = now) }
            }
        }

        private fun tokenText(left: Int) = if (left <= 0) {
            context.getString(R.string.check_token_expired)
        } else {
            context.resources.getQuantityString(R.plurals.check_token_days, left, left)
        }

        private suspend fun post(id: Int, title: Int, text: String): Boolean {
            // Each check opens the Settings section that fixes it (U-S-02, U-S-12).
            val section = when (id) {
                TOKEN_ID -> app.kalil.ui.navigation.SettingsSection.CLAUDE
                RELIABILITY_ID -> app.kalil.ui.navigation.SettingsSection.REMINDERS
                else -> app.kalil.ui.navigation.SettingsSection.BACKUP
            }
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
            return coordinator.post(NotificationKind.DAILY_CHECK, id) { silent ->
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
                    .setContentTitle(context.getString(title)).setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setContentIntent(open).setAutoCancel(true).setSilent(silent).build()
            }
        }

        companion object {
            const val CHANNEL = "checks"
            private const val TOKEN_ID = 7950
            private const val RELIABILITY_ID = 7951
            private const val DRILL_ID = 7952
            private const val WEEK_MILLIS = 7 * 24 * 3_600_000L
        }
    }

@HiltWorker
class DailyChecksWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val checks: SelfChecks,
        private val retention: app.kalil.data.journal.JournalRetention,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            // 011 T607 (FR-H45): the change journal keeps 30 days; first, so a failing check never skips it.
            retention.prune()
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
