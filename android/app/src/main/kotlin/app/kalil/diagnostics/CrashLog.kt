package app.kalil.diagnostics

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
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
 * [exportPending] copies each report to `logs/` in the backup folder and keeps it in app-private
 * `crash/reports/` (the newest [KEEP]); Settings › About shares the latest through the FileProvider.
 * 010 T593 (FR-L51, A-24, D-93 amends D-46): never `Download/Kalil` any more — public storage.
 * Release builds are minified: the `kalil-<v>-mapping.txt` asset on the `v<v>` release decodes the trace (an internal
 * beta build's mapping is in its `kalil-beta-apk` Actions artifact).
 */
object CrashLog {
    private const val DIR = "crash"
    private const val LOG_LINES = "400"
    private const val LOGS_DIR = "logs"
    private const val REPORTS_DIR = "reports"

    /** A-24: reports kept for "Share crash report". */
    const val KEEP = 5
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

    /** Pending reports: a copy to the backup folder's `logs/` (best effort), then kept privately for sharing. */
    fun exportPending(context: Context, backupFolder: BackupFolder?): Int {
        val files = pendingDir(context).listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".txt") }
        val kept = reportsDir(context)
        files.forEach { file ->
            if (backupFolder != null) runCatching { backupFolder.write("$LOGS_DIR/${file.name}", file.readBytes()) }
            if (!file.renameTo(File(kept, file.name))) file.delete() // a same-name report is already kept
        }
        reports(context).drop(KEEP).forEach { it.delete() }
        return files.size
    }

    internal fun pendingDir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /** `files/crash/reports/` — inside the FileProvider's `crash/` path, nowhere public. */
    internal fun reportsDir(context: Context): File = File(pendingDir(context), REPORTS_DIR).apply { mkdirs() }

    /** The kept reports, newest first (names carry the time). */
    fun reports(context: Context): List<File> =
        reportsDir(context).listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".txt") }
            .sortedByDescending { it.name }

    fun latest(context: Context): File? = reports(context).firstOrNull()

    /** The share sheet for a private file under `files/crash/` (a per-URI read grant, FR-L51). */
    fun shareIntent(context: Context, file: File, type: String = "text/plain"): Intent {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri(file.name, uri)
        return Intent.createChooser(send, null)
    }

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
}
