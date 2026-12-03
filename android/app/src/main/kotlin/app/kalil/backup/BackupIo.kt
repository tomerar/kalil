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

    /** The whole stream, or [BackupException.Reason.TOO_LARGE] past [max] bytes (read one byte further to know). */
    fun readCapped(input: InputStream, max: Int = MAX_IMPORT_BYTES): ByteArray {
        val bytes = input.readNBytes(max + 1)
        if (bytes.size > max) throw BackupException(BackupException.Reason.TOO_LARGE, "backup larger than $max bytes")
        return bytes
    }

    /** CPU-bound JSON work (serialize, parse, checksum). */
    suspend fun <T> cpu(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }
}
