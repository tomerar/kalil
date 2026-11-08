package app.kalil.notify

import android.content.Context
import app.kalil.core.model.ReminderType

/**
 * Scheduled-vs-fired times per reminder type, for the "reminder reliability" check (T065):
 * an alarm that was due long ago but never fired means the OS (battery optimisation) killed it.
 * Device-local (no-backup prefs) — it describes this phone, not the owner's data.
 */
object ReminderLog {
    private const val PREFS = "reminder_log"

    data class Entry(val scheduledAt: Long?, val firedAt: Long?)

    fun scheduled(context: Context, type: ReminderType, at: Long, snoozed: Boolean) {
        prefs(context).edit().putLong("scheduled_${type.name}", at).putBoolean("snoozed_${type.name}", snoozed).apply()
    }

    fun fired(context: Context, type: ReminderType, at: Long) {
        prefs(context).edit().putLong("fired_${type.name}", at).apply()
    }

    fun read(context: Context, type: ReminderType): Entry {
        val p = prefs(context)
        return Entry(
            p.getLong("scheduled_${type.name}", 0L).takeIf { it > 0 },
            p.getLong("fired_${type.name}", 0L).takeIf { it > 0 },
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
