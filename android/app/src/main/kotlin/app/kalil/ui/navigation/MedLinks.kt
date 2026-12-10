package app.kalil.ui.navigation

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.kalil.MainActivity
import app.kalil.diagnostics.InternalIntents

/** 016 FR-MA03 (plan §5.4): where a module notification lands — the area, or one of its Tools places. */
enum class MedTarget { AREA, TOOLS_SUMMARY, TOOLS_TASKS }

/**
 * 016 FR-MA03, A-11, A-12, A-20 (plan §5.4): every module notification opens the medication area with the back stack
 * Today › More › area (› Tools). The intent is explicit, internal (`InternalIntents`: another app can't open the
 * area), and each target has its own request code, so a task notification never changes where a dose one leads.
 */
object MedLinks {
    const val ACTION_OPEN_MED = "app.kalil.OPEN_MED"
    const val EXTRA_MED_TARGET = "med_target"

    /** A-12: one PendingIntent request code per target (8300–8302, the module's range). */
    fun requestCode(target: MedTarget): Int = REQUEST_BASE + target.ordinal

    private const val REQUEST_BASE = 8300

    fun intent(context: Context, target: MedTarget): Intent = InternalIntents.stamp(
        context,
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_MED)
            .putExtra(EXTRA_MED_TARGET, target.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )

    fun pending(context: Context, target: MedTarget): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode(target),
        intent(context, target),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * The target [intent] asks for, or null when it is not Kalil's own (A-11): OPEN_MED with its target; a 1.9.6
     * OPEN_SETTINGS › MEDICATION reminder — with the summary flag → Tools › summary, else the area.
     */
    fun targetOf(context: Context, intent: Intent?): MedTarget? {
        if (intent == null || !InternalIntents.trusted(context, intent)) return null
        return when (intent.action) {
            ACTION_OPEN_MED -> intent.getStringExtra(EXTRA_MED_TARGET)
                ?.let { n -> MedTarget.entries.firstOrNull { it.name == n } } ?: MedTarget.AREA
            SettingsLinks.ACTION_OPEN_SETTINGS ->
                if (intent.getStringExtra(SettingsLinks.EXTRA_SECTION) == SettingsSection.MEDICATION.name) {
                    if (intent.getBooleanExtra(SettingsLinks.EXTRA_MED_SUMMARY, false)) {
                        MedTarget.TOOLS_SUMMARY
                    } else {
                        MedTarget.AREA
                    }
                } else {
                    null
                }
            else -> null
        }
    }
}
