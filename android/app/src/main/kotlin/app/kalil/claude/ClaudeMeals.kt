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
            const val HINT_MS = 3 * 60 * 60_000L
        }
    }

/** How the app opens Claude; tests provide their own (an activity start can't be observed reliably there). */
val LocalOpenClaude = androidx.compose.runtime.staticCompositionLocalOf<(Context) -> Boolean> { ClaudeApp::open }

/** The owner's Claude app (D-52): food recognition happens there with the `kalil-meal` skill. */
object ClaudeApp {
    const val PACKAGE = "com.anthropic.claude"

    /** Re-audit C-05: where a newer Kalil is (the beta release). */
    const val UPDATE_URL = "https://github.com/tomerar/kalil/releases/latest"

    fun installed(context: Context): Boolean = context.packageManager.getLaunchIntentForPackage(PACKAGE) != null

    /** Opens Claude; when it isn't installed, its Play Store page. False only if neither could open. */
    fun open(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, launch) ||
            start(context, view("market://details?id=$PACKAGE")) ||
            start(context, view("https://play.google.com/store/apps/details?id=$PACKAGE"))
    }

    fun openUpdate(context: Context): Boolean = start(context, view(UPDATE_URL))

    /**
     * C-10: hand an old photo to Claude. A copy goes to the shared capture folder (the only path the FileProvider
     * exposes); Claude if installed, otherwise the share sheet.
     */
    fun sharePhoto(context: Context, photo: java.io.File): Boolean = runCatching {
        val dir = java.io.File(context.cacheDir, "capture").apply { mkdirs() }
        val copy = java.io.File(dir, "share-${photo.name}").also { photo.copyTo(it, overwrite = true) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", copy)
        val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val toClaude = Intent(send).setPackage(PACKAGE)
        start(context, toClaude.takeIf { installed(context) }) ||
            start(context, Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.getOrDefault(false)

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun start(context: Context, intent: Intent?): Boolean = intent != null &&
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
}
