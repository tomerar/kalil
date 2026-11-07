package app.kalil.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FolderBackupWriterTest {
    @get:Rule val tmp = TemporaryFolder()

    private val root by lazy { tmp.newFolder("Kalil") }
    private val folder by lazy { FileBackupFolder(root) }

    /** Test verifier: content must start with "{" and not contain "BAD". */
    private val verify: (ByteArray) -> Boolean = { String(it).startsWith("{") && "BAD" !in String(it) }
    private val writer by lazy { FolderBackupWriter(folder, verify) }

    @Test
    fun `writes latest atomically and today's daily copy, no tmp left`() {
        writer.write("{v1}", "2026-11-07")
        writer.write("{v2}", "2026-11-07")
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo("{v2}")
        assertThat(File(root, "kalil-latest.json.tmp").exists()).isFalse()
        assertThat(File(root, "daily/kalil-2026-11-07.json").readText()).isEqualTo("{v2}")
    }

    @Test
    fun `keeps only the newest 14 daily snapshots`() {
        (1..20).forEach { writer.write("{d$it}", "2026-11-%02d".format(it)) }
        val names = File(root, "daily").list()!!.sorted()
        assertThat(names).hasSize(14)
        assertThat(names.first()).isEqualTo("kalil-2026-11-07.json")
        assertThat(names.last()).isEqualTo("kalil-2026-11-20.json")
    }

    @Test
    fun `failed verification keeps the previous latest untouched`() {
        writer.write("{good}", "2026-11-07")
        assertThrows(IllegalStateException::class.java) { writer.write("{BAD}", "2026-11-08") }
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo("{good}")
    }

    @Test
    fun `photos are mirrored once`() {
        val photo = tmp.newFile("p.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        writer.write("{v}", "2026-11-07", listOf(FolderBackupWriter.PhotoFile("2026/11/e1.jpg", photo)))
        assertThat(File(root, "photos/2026/11/e1.jpg").readBytes()).isEqualTo(byteArrayOf(1, 2, 3))
    }

    @Test
    fun `restore finds latest, else tmp, else newest valid daily`() {
        writer.write("{old}", "2026-11-06")
        writer.write("{new}", "2026-11-07")
        assertThat(writer.findNewestValid()!!.json).isEqualTo("{new}")

        // Crash between delete and rename: only tmp exists.
        File(root, "kalil-latest.json").renameTo(File(root, "kalil-latest.json.tmp"))
        assertThat(writer.findNewestValid()!!.path).isEqualTo("kalil-latest.json.tmp")

        // Corrupted latest → newest valid daily, flagged.
        File(root, "kalil-latest.json.tmp").delete()
        File(root, "kalil-latest.json").writeText("{BAD}")
        File(root, "daily/kalil-2026-11-07.json").writeText("{BAD}")
        val found = writer.findNewestValid()!!
        assertThat(found.path).isEqualTo("daily/kalil-2026-11-06.json")
        assertThat(found.corruptLatest).isTrue()
    }

    @Test
    fun `empty folder has no backup`() {
        assertThat(writer.findNewestValid()).isNull()
    }
}
