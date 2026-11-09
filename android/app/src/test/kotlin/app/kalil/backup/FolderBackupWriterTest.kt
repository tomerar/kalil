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

    /** Test inspector: "{<iso>|...}" is valid with that time; "NEWER" = newer format; "BAD" invalid. */
    private val inspect: (ByteArray) -> Inspection = { bytes ->
        val s = String(bytes)
        when {
            "NEWER" in s -> Inspection.NewerFormat
            !s.startsWith("{") || "BAD" in s -> Inspection.Invalid
            else -> Inspection.Valid(
                BackupMeta(1, 1, "test", s.removePrefix("{").substringBefore("|").substringBefore("}"), "test"),
            )
        }
    }
    private val writer by lazy { FolderBackupWriter(folder, inspect) }

    private fun at(day: Int, tag: String = "") = "{2026-11-%02dT10:00+07:00|$tag}".format(day)

    @Test
    fun `writes latest atomically and today's daily copy, no tmp left`() {
        writer.write(at(7, "v1"), "2026-11-07")
        writer.write(at(7, "v2"), "2026-11-07")
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo(at(7, "v2"))
        assertThat(File(root, "kalil-latest.json.tmp").exists()).isFalse()
        assertThat(File(root, "daily/kalil-2026-11-07.json").readText()).isEqualTo(at(7, "v2"))
    }

    @Test
    fun `keeps only the newest 14 daily snapshots`() {
        (1..20).forEach { writer.write(at(it), "2026-11-%02d".format(it)) }
        val names = File(root, "daily").list()!!.sorted()
        assertThat(names).hasSize(14)
        assertThat(names.first()).isEqualTo("kalil-2026-11-07.json")
        assertThat(names.last()).isEqualTo("kalil-2026-11-20.json")
    }

    @Test
    fun `failed verification keeps the previous latest untouched`() {
        writer.write(at(7, "good"), "2026-11-07")
        assertThrows(IllegalStateException::class.java) { writer.write("{BAD}", "2026-11-08") }
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo(at(7, "good"))
    }

    @Test
    fun `never overwrites a backup made by a newer app`() {
        File(root, "kalil-latest.json").writeText("{NEWER}")
        assertThrows(NewerFormatInFolderException::class.java) { writer.write(at(7), "2026-11-07") }
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo("{NEWER}")
        assertThat(writer.scan()).isEqualTo(FolderBackupWriter.Scan.NewerFormat)
    }

    @Test
    fun `preserveExisting keeps a copy of the backup already in the folder`() {
        File(root, "kalil-latest.json").writeText(at(1, "someone else's"))
        assertThat(writer.preserveExisting("20261107-130000")).isTrue()
        writer.write(at(7, "mine"), "2026-11-07")
        assertThat(File(root, "kalil-previous-20261107-130000.json").readText()).isEqualTo(at(1, "someone else's"))
        assertThat(
            FolderBackupWriter(FileBackupFolder(tmp.newFolder("empty")), inspect).preserveExisting("x"),
        ).isFalse()
    }

    @Test
    fun `photos are mirrored once, via tmp`() {
        val photo = tmp.newFile("p.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        writer.write(at(7), "2026-11-07", listOf(FolderBackupWriter.PhotoFile("2026/11/e1.jpg", photo)))
        assertThat(File(root, "photos/2026/11/e1.jpg").readBytes()).isEqualTo(byteArrayOf(1, 2, 3))
        assertThat(File(root, "photos/2026/11/e1.jpg.tmp").exists()).isFalse()
    }

    @Test
    fun `scan picks latest, the newer of latest-tmp, else newest valid daily`() {
        writer.write(at(6, "old"), "2026-11-06")
        writer.write(at(7, "new"), "2026-11-07")
        assertThat((writer.scan() as FolderBackupWriter.Scan.Found).json).isEqualTo(at(7, "new"))

        // Delete of the old latest failed: newer data sits in tmp → tmp wins.
        File(root, "kalil-latest.json").writeText(at(6, "old"))
        File(root, "kalil-latest.json.tmp").writeText(at(8, "newest"))
        assertThat((writer.scan() as FolderBackupWriter.Scan.Found).path).isEqualTo("kalil-latest.json.tmp")

        // Corrupted latest and no tmp → newest valid daily, flagged.
        File(root, "kalil-latest.json.tmp").delete()
        File(root, "kalil-latest.json").writeText("{BAD}")
        File(root, "daily/kalil-2026-11-07.json").writeText("{BAD}")
        val found = writer.scan() as FolderBackupWriter.Scan.Found
        assertThat(found.path).isEqualTo("daily/kalil-2026-11-06.json")
        assertThat(found.corruptLatest).isTrue()
    }

    @Test
    fun `empty folder has no backup`() {
        assertThat(writer.scan()).isEqualTo(FolderBackupWriter.Scan.None)
    }
}
