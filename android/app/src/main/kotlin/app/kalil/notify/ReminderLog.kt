package app.kalil.notify

import android.content.Context
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType

/**
 * Per reminder type: when it was scheduled, when it fired, a pending snooze, and the last time a
 * scheduled reminder never fired (the OS killed it) — for the "reminder reliability" check (T065).
 * Device-local (no-backup prefs): it describes this phone, not the owner's data.
 */
object ReminderLog {
    private const val PREFS = "reminder_log"

    data class Entry(
        val scheduledAt: Long?,
        val firedAt: Long?,
        val snoozedUntil: Long? = null,
        val snoozedSlot: MealSlot? = null,
        val missedAt: Long? = null,
    ) {
        /** A missed reminder that hasn't been followed by a successful one yet. */
        val missedRecently: Boolean get() = missedAt != null && (firedAt == null || firedAt < missedAt)
    }

    fun scheduled(context: Context, type: ReminderType, at: Long, snoozed: Boolean) {
        prefs(context).edit().putLong(key("scheduled", type), at).putBoolean(key("snoozed", type), snoozed).apply()
    }

    /** Fired: also ends any snooze. */
    fun fired(context: Context, type: ReminderType, at: Long) {
        prefs(
            context,
        ).edit().putLong(
            key("fired", type),
            at,
        ).remove(key("snooze_until", type)).remove(key("snooze_slot", type)).apply()
        bump(context, WEEK_FIRED)
    }

    /** R04: counts since the last weekly self-check. */
    fun week(context: Context): Pair<Int, Int> = prefs(context).let {
        it.getInt(WEEK_FIRED, 0) to
            it.getInt(WEEK_MISSED, 0)
    }

    fun resetWeek(context: Context) = prefs(context).edit().putInt(WEEK_FIRED, 0).putInt(WEEK_MISSED, 0).apply()

    private fun bump(context: Context, name: String) {
        val p = prefs(context)
        p.edit().putInt(name, p.getInt(name, 0) + 1).apply()
    }

    private const val WEEK_FIRED = "week_fired"
    private const val WEEK_MISSED = "week_missed"

    fun snooze(context: Context, type: ReminderType, until: Long, slot: MealSlot?) {
        prefs(
            context,
        ).edit().putLong(key("snooze_until", type), until).putString(key("snooze_slot", type), slot?.name).apply()
    }

    fun missed(context: Context, type: ReminderType, scheduledAt: Long) {
        prefs(context).edit().putLong(key("missed", type), scheduledAt).apply()
        bump(context, WEEK_MISSED)
    }

    /** Turned off (or never possible): nothing pending, nothing to report. */
    fun cancelled(context: Context, type: ReminderType) {
        prefs(context).edit().remove(key("scheduled", type)).remove(key("missed", type))
            .remove(key("snooze_until", type)).remove(key("snooze_slot", type)).apply()
    }

    fun read(context: Context, type: ReminderType): Entry {
        val p = prefs(context)

        fun long(name: String) = p.getLong(key(name, type), 0L).takeIf { it > 0 }
        return Entry(
            scheduledAt = long("scheduled"),
            firedAt = long("fired"),
            snoozedUntil = long("snooze_until"),
            snoozedSlot = p.getString(key("snooze_slot", type), null)?.let { s ->
                MealSlot.entries.firstOrNull {
                    it.name ==
                        s
                }
            },
            missedAt = long("missed"),
        )
    }

    private fun key(name: String, type: ReminderType) = "${name}_${type.name}"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
