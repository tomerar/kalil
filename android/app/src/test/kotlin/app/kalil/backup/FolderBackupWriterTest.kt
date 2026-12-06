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
    fun `SM-D-14 killed between delete latest and rename tmp - the next run never overwrites the only good copy`() {
        writer.write(at(7, "v1"), "2026-11-07")
        // The v2 run died after deleting latest: its verified tmp is now the only good copy.
        File(root, "kalil-latest.json").delete()
        File(root, "kalil-latest.json.tmp").writeText(at(8, "v2"))
        // The next run fails verification (e.g. a corrupting provider): v2 must still be there.
        assertThrows(IllegalStateException::class.java) { writer.write("{BAD}", "2026-11-09") }
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo(at(8, "v2"))
        val found = writer.scan() as FolderBackupWriter.Scan.Found
        assertThat(found.json).isEqualTo(at(8, "v2"))
    }

    @Test
    fun `SM-D-14 kalil-previous copies are pruned to the newest 10`() {
        writer.write(at(7), "2026-11-07")
        (1..12).forEach { writer.preserveExisting("20261107-1000%02d".format(it)) }
        val kept = root.list()!!.filter { it.startsWith("kalil-previous-") }.sorted()
        assertThat(kept).hasSize(FolderBackupWriter.KEEP_PREVIOUS)
        assertThat(kept.first()).isEqualTo("kalil-previous-20261107-100003.json")
        assertThat(kept.last()).isEqualTo("kalil-previous-20261107-100012.json")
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
    fun `R3-01 two previous copies in the same second never overwrite each other`() {
        File(root, "kalil-latest.json").writeText(at(1, "F"))
        assertThat(writer.preserveExisting("20261109-120000")).isTrue()
        writer.write(at(7, "stale"), "2026-11-07")
        assertThat(writer.preserveExisting("20261109-120000")).isTrue() // the R2-07 retry, same second
        writer.write(at(7, "restored"), "2026-11-07")
        val kept = root.list()!!.filter { it.startsWith("kalil-previous-") }
        assertThat(kept.map { File(root, it).readText() }).containsExactly(at(1, "F"), at(7, "stale"))
        // Pruning orders the suffixed copy after its first: the oldest goes first, never F's same-second twin.
        (1..9).forEach { writer.preserveExisting("20261109-1201%02d".format(it)) }
        val left = root.list()!!.filter { it.startsWith("kalil-previous-") }
        assertThat(left).hasSize(FolderBackupWriter.KEEP_PREVIOUS)
        assertThat(left).doesNotContain("kalil-previous-20261109-120000.json")
        assertThat(left).contains("kalil-previous-20261109-120000-2.json")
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

    /**
     * 012 T632 (FR-W73, A-28): `preserveExisting` reads the file it keeps once — the copy is those same bytes. A second
     * read of the same file returns null here (the file changed or vanished in between): before, `read(source)!!`
     * threw; now the bytes already read are kept.
     */
    @Test
    fun `FR-W73 A-28 preserveExisting reads the kept file once - a second read returning null changes nothing`() {
        writer.write(at(7, "theirs"), "2026-11-07")
        val reads = mutableMapOf<String, Int>()
        val once = object : BackupFolder by folder {
            override fun read(path: String): ByteArray? {
                val n = reads.merge(path, 1, Int::plus)!!
                return if (n > 1) null else folder.read(path)
            }
        }
        assertThat(FolderBackupWriter(once, inspect).preserveExisting("20261107-130000")).isTrue()
        assertThat(File(root, "kalil-previous-20261107-130000.json").readText()).isEqualTo(at(7, "theirs"))
        assertThat(reads["kalil-latest.json"]).isEqualTo(1)
    }
}
