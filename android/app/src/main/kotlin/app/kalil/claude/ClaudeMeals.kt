package app.kalil.claude

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 003 T351/T352 (D-52): a Claude answer handed to Kalil — by Share, the clipboard banner or "Paste from
 * Claude" — waiting for the review screen. One at a time; the review screen takes it and keeps it in its own
 * saved state, so a large shared chat never travels in a navigation route.
 */
@Singleton
class ClaudeMealInbox
    @Inject
    constructor() {
        @Volatile private var text: String? = null

        fun put(answer: String) {
            text = answer
        }

        fun take(): String? = text.also { text = null }
    }

/** How the app opens Claude; tests provide their own (an activity start can't be observed reliably there). */
val LocalOpenClaude = androidx.compose.runtime.staticCompositionLocalOf<(Context) -> Boolean> { ClaudeApp::open }

/** The owner's Claude app (D-52): food recognition happens there with the `kalil-meal` skill. */
object ClaudeApp {
    const val PACKAGE = "com.anthropic.claude"

    /** How to add the skill to Claude (skills/kalil-meal/README.md). */
    const val SKILL_GUIDE_URL = "https://github.com/tomerar/kalil/blob/main/skills/kalil-meal/README.md"

    fun installed(context: Context): Boolean = context.packageManager.getLaunchIntentForPackage(PACKAGE) != null

    /** Opens Claude; when it isn't installed, its Play Store page. False only if neither could open. */
    fun open(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, launch) ||
            start(context, view("market://details?id=$PACKAGE")) ||
            start(context, view("https://play.google.com/store/apps/details?id=$PACKAGE"))
    }

    fun openSkillGuide(context: Context): Boolean = start(context, view(SKILL_GUIDE_URL))

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun start(context: Context, intent: Intent?): Boolean = intent != null &&
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
}
