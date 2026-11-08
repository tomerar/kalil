package app.kalil.diagnostics

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.FileBackupFolder
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CrashLogTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `report holds versions, the full cause chain and the log`() {
        val error = IllegalStateException("outer", IllegalArgumentException("empty range"))
        val text = CrashLog.report("main", error, "log line\n")
        assertThat(text).contains("app: ")
        assertThat(text).contains("thread: main")
        assertThat(text).contains("IllegalStateException: outer")
        assertThat(text).contains("Caused by: java.lang.IllegalArgumentException: empty range")
        assertThat(text).endsWith("log line\n")
    }

    @Test
    fun `pending report is copied to the backup folder logs and then removed`() {
        CrashLog.pendingDir(context).resolve("kalil-crash-1.txt").writeText("boom")
        val root = tmp.newFolder("backup")

        val exported = CrashLog.exportPending(context, FileBackupFolder(root))

        assertThat(exported).isEqualTo(1)
        assertThat(root.resolve("logs/kalil-crash-1.txt").readText()).isEqualTo("boom")
        assertThat(CrashLog.pendingDir(context).listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun `nothing pending is a no-op`() {
        CrashLog.pendingDir(context).listFiles().orEmpty().forEach { it.delete() }
        assertThat(CrashLog.exportPending(context, null)).isEqualTo(0)
    }
}
