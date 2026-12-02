package app.kalil.ui.closeday

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.kalil.MainActivity
import app.kalil.R

/**
 * 008 FR-E20, A-7: the launcher shortcut „צלם ארוחה“ (long-press Kalil's icon) — dynamic, built from the running
 * package at app start, so `app.kalil`, `.beta` and `.dev` each get their own. No new permission.
 */
object SnapShortcut {
    const val ID = "snap-now"
    const val ACTION = "app.kalil.SNAP_NOW"

    fun intent(context: Context): Intent = Intent(context, MainActivity::class.java).setAction(ACTION)

    fun info(context: Context): ShortcutInfoCompat = ShortcutInfoCompat.Builder(context, ID)
        .setShortLabel(context.getString(R.string.snap_shortcut))
        .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_snap))
        .setIntent(intent(context))
        .build()

    /** At app start (and after a language change): published or updated in place; a launcher without them = no-op. */
    fun publish(
        context: Context,
    ): Boolean = runCatching { ShortcutManagerCompat.pushDynamicShortcut(context, info(context)) }
        .isSuccess
}
