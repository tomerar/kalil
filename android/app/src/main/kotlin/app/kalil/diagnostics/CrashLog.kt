package app.kalil.diagnostics

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import app.kalil.BuildConfig
import app.kalil.backup.BackupFolder
import app.kalil.core.security.Redaction
import app.kalil.med.MedNames
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Hotfix 1.0.1 — crash reports the owner can share without a computer.
 *
 * On a crash the report (versions, device, stack trace, the app's recent log lines) is written to
 * internal storage — the only write that is safe while the process dies. On the next start
 * [exportPending] copies each report to `Download/Kalil/` (works before a backup folder exists,
 * e.g. during onboarding) and to `logs/` in the backup folder, then deletes the internal copy.
 * Beta builds are minified: the matching `*-mapping.txt` on the GitHub release decodes the trace.
 */
object CrashLog {
    private const val DIR = "crash"
    private const val LOG_LINES = "400"
    private const val LOGS_DIR = "logs"
    private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val name = "kalil-crash-${ZonedDateTime.now().format(STAMP)}.txt"
                save(pendingDir(app), name, report(thread.name, error, recentLog()))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** SM-D-18: tmp → rename, so a crash while writing never leaves half a report that looks complete. */
    internal fun save(dir: File, name: String, text: String) {
        val tmp = dir.resolve("$name.tmp")
        tmp.writeText(text)
        tmp.renameTo(dir.resolve(name))
    }

    /** Copies pending reports out; a report is deleted only after at least one copy succeeded. */
    fun exportPending(context: Context, backupFolder: BackupFolder?): Int {
        val files = pendingDir(context).listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".txt") }
        files.forEach { file ->
            val bytes = file.readBytes()
            val toDownloads = runCatching { writeToDownloads(context, file.name, bytes) }.isSuccess
            val toFolder = backupFolder != null &&
                runCatching { backupFolder.write("$LOGS_DIR/${file.name}", bytes) }.isSuccess
            if (toDownloads || toFolder) file.delete()
        }
        return files.size
    }

    internal fun pendingDir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /**
     * 009 A-7 (FR-RX54, R7): the trace and the log lines go through [Redaction] with every text typed into the module,
     * held in memory or, before that is filled, read from its device-local list ([MedNames.forCrash]) — no Room read
     * while the process dies.
     */
    internal fun report(threadName: String, error: Throwable, log: String): String {
        val names = MedNames.forCrash()
        val trace = Redaction.redact(
            StringWriter().also {
                error.printStackTrace(PrintWriter(it))
            }.toString(),
            names = names,
        )
        val lines = Redaction.redact(log, names = names)
        return buildString {
            appendLine("Kalil crash report")
            appendLine("time: ${ZonedDateTime.now()}")
            appendLine("app: ${BuildConfig.APPLICATION_ID} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("thread: $threadName")
            appendLine()
            appendLine("== stack trace ==")
            appendLine(trace)
            appendLine("== recent app log ==")
            append(lines)
        }
    }

    /** This process's own recent logcat lines (no permission needed for one's own pid). */
    private fun recentLog(): String = runCatching {
        ProcessBuilder("logcat", "-d", "-t", LOG_LINES, "--pid=${android.os.Process.myPid()}")
            .redirectErrorStream(true)
            .start()
            .inputStream
            .bufferedReader()
            .use { it.readText() }
    }.getOrElse { "(log unavailable: ${it.message})" }

    internal fun writeToDownloads(context: Context, name: String, bytes: ByteArray) {
        val values =
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Kalil")
            }
        val resolver = context.contentResolver
        val uri =
            checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)) { "insert failed" }
        checkNotNull(resolver.openOutputStream(uri)) { "no output stream" }.use { it.write(bytes) }
    }
}
