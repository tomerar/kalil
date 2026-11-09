package app.kalil.coach

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.data.entity.WeeklySummaryEntity
import app.kalil.movement.formatInt
import app.kalil.notify.canNotify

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

    @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
    fun post(context: Context, row: WeeklySummaryEntity, silent: Boolean = false) {
        if (!canNotify(context)) return
        val s = WeeklySummary.parse(row) ?: return
        val text = context.getString(
            R.string.weekly_notice_text,
            formatInt(context, s.daysLogged),
            s.avgKcal?.let { formatInt(context, it) } ?: "—",
            s.workouts,
        )
        val open = PendingIntent.getActivity(
            context,
            ID,
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PROGRESS).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_kalil)
            .setContentTitle(context.getString(R.string.weekly_notice_title)).setContentText(text)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(text),
            ).setContentIntent(open).setAutoCancel(true)
            .setSilent(silent) // quiet hours: no sound (review M5)
            .build()
        NotificationManagerCompat.from(context).notify(ID, n)
    }
}
