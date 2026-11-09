package app.kalil.coach

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.core.notify.NotificationKind
import app.kalil.data.entity.WeeklySummaryEntity
import app.kalil.movement.formatInt
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.HeldNotice

/** "Your week in review" — one notification, opens Progress' weekly card. */
object WeeklySummaryNotice {
    const val CHANNEL = "weekly"
    private const val ID = 7900

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.channel_weekly),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }

    /**
     * T447a: through the gate — in quiet hours it is held until they end (saved in the ledger, so a reboot can't lose
     * it, B17) instead of the old silent post. True = posted or held: the row counts as announced.
     */
    suspend fun post(context: Context, coordinator: AlarmCoordinator, row: WeeklySummaryEntity): Boolean {
        val s = WeeklySummary.parse(row) ?: return false
        val text = context.getString(
            R.string.weekly_notice_text,
            formatInt(context, s.daysLogged),
            s.avgKcal?.let { formatInt(context, it) } ?: "—",
            s.workouts,
        )
        val open = Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PROGRESS)
        val notice = HeldNotice(
            ID,
            CHANNEL,
            context.getString(R.string.weekly_notice_title),
            text,
            open.toUri(0),
        )
        return coordinator.notice(NotificationKind.WEEKLY_SUMMARY, notice)
    }
}
