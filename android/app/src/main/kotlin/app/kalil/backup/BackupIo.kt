package app.kalil.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

/**
 * 010 T594 (FR-L53, FR-L54, K-21, K-32): a backup file is someone else's input until it parses. The import reads at
 * most [MAX_IMPORT_BYTES] (a real backup is far smaller; a huge file would exhaust memory before parsing), and the
 * JSON work of export, back-up-now and import runs on [Dispatchers.Default], never on the main thread.
 */
object BackupIo {
    const val MAX_IMPORT_BYTES = 50 * 1024 * 1024
    private const val BUFFER = 64 * 1024

    /** The whole stream, or [BackupException.Reason.TOO_LARGE] past [max] bytes (no readNBytes before API 33). */
    fun readCapped(input: InputStream, max: Int = MAX_IMPORT_BYTES): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(BUFFER)
        while (true) {
            val n = input.read(buf, 0, minOf(buf.size, max + 1 - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > max) {
                throw BackupException(BackupException.Reason.TOO_LARGE, "backup larger than $max bytes")
            }
        }
        return out.toByteArray()
    }

    /** CPU-bound JSON work (serialize, parse, checksum). */
    suspend fun <T> cpu(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }
}
