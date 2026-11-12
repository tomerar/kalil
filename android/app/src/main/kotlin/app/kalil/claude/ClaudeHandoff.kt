package app.kalil.claude

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * 005 T470 (FR-P01, A-8, A-9, D-64): one photo — and, from Snap, the bundled instructions — to Claude in one
 * `ACTION_SEND`. [build] is pure (unit-tested); [send] tries the ordered fallbacks through a [Launcher], so a test can
 * play any phone. C-10 (an old meal photo, no text) and the Snap handoff share this one path.
 */
object ClaudeHandoff {
    const val MIME = "image/jpeg"

    /** What a [send] did. [NONE] = nothing could open: the caller offers the 1.4.1 route (D-60). */
    enum class Outcome { CLAUDE, CHOOSER, STORE, NONE }

    /** What a send needs from Android. */
    interface Launcher {
        fun installed(): Boolean

        fun resolves(intent: Intent): Boolean

        /** False when nothing handles it (ActivityNotFoundException). */
        fun start(intent: Intent): Boolean

        /** Claude's Play Store page (as [ClaudeApp.open] does when Claude is missing). */
        fun openStore(): Boolean
    }

    /** Our FileProvider's content:// URI for a file in `cache/capture/` — never a file:// one. */
    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** The share: a JPEG as a stream and as ClipData (so the read grant reaches the receiver), [text] as EXTRA_TEXT. */
    fun build(photo: Uri, text: String?): Intent = Intent(Intent.ACTION_SEND).apply {
        type = MIME
        putExtra(Intent.EXTRA_STREAM, photo)
        text?.let { putExtra(Intent.EXTRA_TEXT, it) }
        clipData = ClipData.newRawUri("", photo)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** The same share, to Claude only. */
    fun direct(send: Intent): Intent = Intent(send).setPackage(ClaudeApp.PACKAGE)

    /** The system share sheet with the same extras (createChooser carries the ClipData and the grant). */
    fun chooser(send: Intent): Intent = Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * A-9: Claude missing → the Play Store ([storeIfMissing], Snap) or the share sheet (C-10); Claude here → Claude,
     * else (doesn't resolve, or the start fails) the chooser; nothing at all → [Outcome.NONE].
     */
    fun send(launcher: Launcher, photo: Uri, text: String?, storeIfMissing: Boolean): Outcome {
        val send = build(photo, text)
        if (!launcher.installed()) {
            return when {
                storeIfMissing -> if (launcher.openStore()) Outcome.STORE else Outcome.NONE
                launcher.start(chooser(send)) -> Outcome.CHOOSER
                else -> Outcome.NONE
            }
        }
        val direct = direct(send)
        return when {
            launcher.resolves(direct) && launcher.start(direct) -> Outcome.CLAUDE
            launcher.start(chooser(send)) -> Outcome.CHOOSER
            else -> Outcome.NONE
        }
    }

    /** The real phone: `queryIntentActivities` (Claude is in the manifest's `<queries>`). */
    class AndroidLauncher(private val context: Context) : Launcher {
        override fun installed(): Boolean = ClaudeApp.installed(context)

        override fun resolves(intent: Intent): Boolean =
            context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()

        override fun start(intent: Intent): Boolean = ClaudeApp.start(context, intent)

        override fun openStore(): Boolean = ClaudeApp.openStore(context)
    }
}
