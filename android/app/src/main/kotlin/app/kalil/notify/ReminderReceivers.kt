package app.kalil.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import kotlinx.coroutines.flow.first
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    scope.launch {
        try {
            runCatching { block() }.onFailure { app.kalil.util.KLog.w("KalilReminders", "receiver failed", it) }
        } finally {
            pending.finish()
        }
    }
}

private fun Intent.type() = getStringExtra(ReminderScheduler.EXTRA_TYPE)?.let { t ->
    ReminderType.entries.firstOrNull {
        it.name ==
            t
    }
}

private fun Intent.slot() = getStringExtra(ReminderScheduler.EXTRA_SLOT)?.let { s ->
    MealSlot.entries.firstOrNull {
        it.name ==
            s
    }
}

/** Alarm fired, phone rebooted or app updated → show (if relevant) and re-arm all reminders (FR-023). */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ReminderScheduler.ACTION_FIRE -> intent.type()?.let { type ->
                async { scheduler.fire(type, intent.slot()) }
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> async { scheduler.rescheduleAll() }
        }
    }
}

/** Notification actions that work without opening the app: +250/+500 ml, Later, inline weight (FR-021). */
@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler

    @Inject lateinit var water: WaterRepository

    @Inject lateinit var weights: WeightRepository

    override fun onReceive(context: Context, intent: Intent) {
        val nm = NotificationManagerCompat.from(context)
        when (intent.action) {
            ReminderScheduler.ACTION_WATER -> async {
                val ml = intent.getIntExtra(ReminderScheduler.EXTRA_ML, 0)
                if (ml in 1..WaterRepository.MAX_ML_PER_ENTRY) {
                    water.add(ml)
                    scheduler.answerWater(ml) // re-audit R-08: "✓ 250 ml saved · today 1,250 / 2,500 ml"
                } else {
                    nm.cancel(ReminderScheduler.notificationId(ReminderType.WATER))
                }
            }
            ReminderScheduler.ACTION_SNOOZE -> intent.type()?.let { type ->
                async { scheduler.snooze(type, intent.slot()) }
            }
            ReminderScheduler.ACTION_WEIGHT -> async {
                val text = RemoteInput.getResultsFromIntent(
                    intent,
                )?.getCharSequence(ReminderScheduler.EXTRA_WEIGHT)?.toString()
                // Same bounds as the app's weight dialog; the notification says what happened (003 T320, U-D-08).
                // A-05: a big jump from the last weight is asked in the app first (as the in-app dialog does).
                val previous = weights.observeLatest().first()?.kg
                val reply = app.kalil.core.reminders.WeighInReply.check(
                    app.kalil.core.reminders.WeighInReply.parse(text),
                    previous,
                )
                if (reply is app.kalil.core.reminders.WeighInReply.Result.Saved) weights.logToday(reply.kg)
                scheduler.answerWeighIn(reply)
            }
        }
    }
}
