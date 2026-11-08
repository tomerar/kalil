package app.kalil.util

import android.util.Log
import app.kalil.core.security.Redaction

/**
 * The only logger in the app (R12): every message and exception text is redacted before it reaches
 * logcat, so a token or API key inside an error never leaks. Stack traces keep their frames.
 */
object KLog {
    fun w(tag: String, message: String, error: Throwable? = null) {
        Log.w(tag, Redaction.redact(message), error?.let { Redacted(it) })
    }

    /** Same frames, redacted message (and cause chain). */
    private class Redacted(original: Throwable) : Exception(
        "${original.javaClass.simpleName}: ${Redaction.redact(original.message.orEmpty())}",
        original.cause?.let { Redacted(it) },
    ) {
        init {
            stackTrace = original.stackTrace
        }
    }
}
