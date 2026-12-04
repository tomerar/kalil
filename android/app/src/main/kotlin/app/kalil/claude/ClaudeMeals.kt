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

        @Volatile private var meal: Pair<String, Long>? = null

        fun put(answer: String) {
            text = answer
        }

        fun take(): String? = text.also { text = null }

        /**
         * Re-audit C-06: the meal he chose before going to Claude (Add food chips, a meal card, a reminder). Used when
         * Claude's block has no slot; forgotten after [HINT_MS] (a later snack must not land in this dinner).
         */
        fun mealHint(slot: String?, now: Long) {
            meal = slot?.let { it to now }
        }

        fun takeMealHint(now: Long): String? = meal?.takeIf { now - it.second < HINT_MS }?.first.also { meal = null }

        /** 007 A-23: the meal hint without taking it ("הזנה ידנית" on the problem screen keeps the meal). */
        fun peekMealHint(now: Long): String? = meal?.takeIf { now - it.second < HINT_MS }?.first

        @Volatile private var day: Pair<String, Long>? = null

        /**
         * T408 (L9): the earlier day Today showed when he went to Claude (yyyy-MM-dd); the imported meal goes there.
         * Null = now. Forgotten after [HINT_MS] like the meal hint.
         */
        fun dayHint(value: String?, now: Long) {
            day = value?.let { it to now }
        }

        fun takeDayHint(now: Long): String? = day?.takeIf { now - it.second < HINT_MS }?.first.also { day = null }

        private companion object {
            /** D5-03: one window for the meal hint and the Snap loop (A-10 rule 3) — the same constant. */
            const val HINT_MS = app.kalil.core.claude.SnapLoopStats.WINDOW_MS
        }
    }

/** How the app opens Claude; tests provide their own (an activity start can't be observed reliably there). */
val LocalOpenClaude = androidx.compose.runtime.staticCompositionLocalOf<(Context) -> Boolean> { ClaudeApp::open }

/** The owner's Claude app (D-52): food recognition happens there with the `kalil-meal` skill. */
object ClaudeApp {
    const val PACKAGE = "com.anthropic.claude"

    /** Re-audit C-05: where a newer Kalil is — T581: the one shared constant. */
    const val UPDATE_URL = app.kalil.ui.handoff.SystemIntents.UPDATE_URL

    fun installed(context: Context): Boolean = context.packageManager.getLaunchIntentForPackage(PACKAGE) != null

    /** Opens Claude; when it isn't installed, its Play Store page. False only if neither could open. */
    fun open(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, launch) || openStore(context)
    }

    /** Claude's Play Store page (the app, else the web page). */
    internal fun openStore(context: Context): Boolean = start(context, view("market://details?id=$PACKAGE")) ||
        start(context, view("https://play.google.com/store/apps/details?id=$PACKAGE"))

    fun openUpdate(context: Context): Boolean = start(context, view(UPDATE_URL))

    /**
     * C-10: hand an old photo to Claude. A copy goes to the shared capture folder (the only path the FileProvider
     * exposes; the 005 start-up sweep deletes it after 24 h); Claude if installed, otherwise the share sheet. A-8: the
     * same [ClaudeHandoff] share as Snap, without text.
     */
    fun sharePhoto(context: Context, photo: java.io.File): Boolean = runCatching {
        val dir = app.kalil.food.PhotoStore.captureDir(context).apply { mkdirs() }
        val copy = java.io.File(dir, "share-${photo.name}").also { photo.copyTo(it, overwrite = true) }
        val uri = ClaudeHandoff.uriFor(context, copy)
        val launcher = ClaudeHandoff.AndroidLauncher(context)
        ClaudeHandoff.send(launcher, uri, null, storeIfMissing = false) != ClaudeHandoff.Outcome.NONE
    }.getOrDefault(false)

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    internal fun start(context: Context, intent: Intent?): Boolean = intent != null &&
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
}
