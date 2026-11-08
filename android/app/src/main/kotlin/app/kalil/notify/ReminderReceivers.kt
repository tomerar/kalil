package app.kalil.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.core.target.TargetCalculator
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
            runCatching { block() }.onFailure { Log.w("KalilReminders", "receiver failed", it) }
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
                if (ml in 1..WaterRepository.MAX_ML_PER_ENTRY) water.add(ml)
                nm.cancel(ReminderScheduler.notificationId(ReminderType.WATER))
            }
            ReminderScheduler.ACTION_SNOOZE -> intent.type()?.let { type ->
                async { scheduler.snooze(type, intent.slot()) }
            }
            ReminderScheduler.ACTION_WEIGHT -> async {
                val text = RemoteInput.getResultsFromIntent(
                    intent,
                )?.getCharSequence(ReminderScheduler.EXTRA_WEIGHT)?.toString()
                val kg = text?.replace(',', '.')?.trim()?.toDoubleOrNull()
                // Same bounds as the app's weight dialog; anything else is ignored (never saved).
                if (kg != null &&
                    kg in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG
                ) {
                    weights.logToday(kg)
                }
                nm.cancel(ReminderScheduler.notificationId(ReminderType.WEIGH_IN))
            }
        }
    }
}
