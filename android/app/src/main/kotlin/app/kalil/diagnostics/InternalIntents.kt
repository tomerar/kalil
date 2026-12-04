package app.kalil.diagnostics

import android.content.Context
import android.content.Intent
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * 010 T593 (FR-L52, K-28, A-21): `MainActivity` is exported (the launcher, Share), so any app can send it Kalil's
 * action names. A state-changing action (a Claude message marked opened, the visit-summary flag) is acted on only when
 * the intent carries this install's token — an unguessable value in noBackupFilesDir, stamped on Kalil's own
 * PendingIntents. Navigation stays open (1.8.0 shortcuts and widgets don't carry it).
 */
object InternalIntents {
    const val EXTRA_TOKEN = "app.kalil.internal_token"
    private const val FILE = "internal-intent-token"
    private const val BYTES = 32

    @Volatile private var cached: String? = null

    fun stamp(context: Context, intent: Intent): Intent = intent.putExtra(EXTRA_TOKEN, token(context))

    fun trusted(context: Context, intent: Intent?): Boolean {
        val sent = runCatching { intent?.getStringExtra(EXTRA_TOKEN) }.getOrNull() ?: return false
        return MessageDigest.isEqual(sent.toByteArray(), token(context).toByteArray())
    }

    private fun token(context: Context): String = cached ?: synchronized(this) {
        cached ?: run {
            val file = File(context.noBackupFilesDir, FILE)
            val stored = runCatching { file.readText().trim() }.getOrNull()?.takeIf { it.length == BYTES * 2 }
            stored ?: ByteArray(BYTES).also { SecureRandom().nextBytes(it) }
                .joinToString("") { "%02x".format(it) }
                .also { fresh ->
                    val tmp = File(file.path + ".tmp")
                    tmp.writeText(fresh)
                    tmp.renameTo(file)
                }
        }.also { cached = it }
    }

    @androidx.annotation.VisibleForTesting
    internal fun forgetForTest() {
        cached = null
    }
}
