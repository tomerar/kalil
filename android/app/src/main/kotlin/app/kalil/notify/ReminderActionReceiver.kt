package app.kalil.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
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
    ReminderType.entries.firstOrNull { it.name == t }
}

private fun Intent.slot() = getStringExtra(ReminderScheduler.EXTRA_SLOT)?.let { s ->
    MealSlot.entries.firstOrNull { it.name == s }
}

/**
 * Notification actions that work without opening the app: +250/+500 ml, Later, inline weight (FR-021), and the
 * Undo of a notification log (B7). Alarms and system triggers go to [AlarmTriggerReceiver] (T446c).
 */
@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler

    @Inject lateinit var drinks: QuickDrink

    @Inject lateinit var weights: WeightRepository

    @Inject lateinit var meals: MealQuickLog

    override fun onReceive(context: Context, intent: Intent) {
        val nm = NotificationManagerCompat.from(context)
        when (intent.action) {
            ReminderScheduler.ACTION_WATER -> async {
                val ml = intent.getIntExtra(ReminderScheduler.EXTRA_ML, 0)
                if (ml in 1..WaterRepository.MAX_ML_PER_ENTRY) {
                    // NEW-13: once per firing — a repeated tap or a redelivered broadcast adds nothing.
                    val action = intent.getStringExtra(ReminderScheduler.EXTRA_ACTION_ID)
                    val drink = intent.getStringExtra(ReminderScheduler.EXTRA_DRINK) ?: DrinkCatalog.WATER
                    val id = drinks.log(drink, ml, action)
                    // re-audit R-08 / T414e: "✓ 250 ml saved · today 1,250 / 2,500 ml" · Undo (נשמר · בטל)
                    if (id != null) scheduler.answerWater(ml, id, drink)
                } else {
                    nm.cancel(ReminderScheduler.notificationId(ReminderType.WATER))
                }
            }
            ReminderScheduler.ACTION_UNDO -> async { undo(intent, nm) }
            // T418 (US-L9, DR-B10): log the meal from the notification, once per firing (B7), "נשמר · בטל".
            ReminderScheduler.ACTION_SAME_AS_YESTERDAY, ReminderScheduler.ACTION_LOG_FAVORITE ->
                intent.slot()?.let { slot -> async { quickMeal(intent, slot) } }
            ReminderScheduler.ACTION_MUTE -> intent.type()?.let { type ->
                async { scheduler.muteToday(type, intent.slot()) }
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

    /** B7: the inverse of exactly the row the notification logged — idempotent (a second tap changes nothing). */
    private suspend fun undo(intent: Intent, nm: NotificationManagerCompat) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_UNDO_ID) ?: return
        when (intent.getStringExtra(ReminderScheduler.EXTRA_UNDO_KIND)) {
            ReminderScheduler.UNDO_WATER -> {
                drinks.undo(id) // G13: its linked food goes too
                nm.cancel(ReminderScheduler.notificationId(ReminderType.WATER))
            }
            ReminderScheduler.UNDO_FOOD -> {
                meals.undo(id.split(ReminderScheduler.IDS_SEPARATOR).filter { it.isNotBlank() })
                intent.slot()?.let { nm.cancel(ReminderScheduler.notificationId(ReminderType.MEAL, it)) }
            }
        }
    }

    /** T418: "כמו אתמול" or his favorite, once per firing; a repeat tap (nothing new) changes nothing. */
    private suspend fun quickMeal(intent: Intent, slot: MealSlot) {
        val firing = intent.getStringExtra(ReminderScheduler.EXTRA_ACTION_ID) ?: return
        val ids = when (intent.action) {
            ReminderScheduler.ACTION_SAME_AS_YESTERDAY -> meals.sameAsYesterday(slot, firing)
            else -> intent.getStringExtra(ReminderScheduler.EXTRA_FOOD_ID)
                ?.let { meals.logFavorite(it, slot, firing) }.orEmpty()
        }
        if (ids.isNotEmpty()) scheduler.answerMeal(slot, ids)
    }
}
