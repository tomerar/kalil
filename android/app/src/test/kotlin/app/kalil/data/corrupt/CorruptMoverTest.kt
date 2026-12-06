package app.kalil.data.corrupt

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/**
 * 012 FR-W70, A-5 (R71, F70 I1): the move aside never loses the database. Failures are injected between the steps
 * (copy, disk full, size check, marker rename, delete): every one of them leaves the original byte-identical where it
 * was. A-1 (F70 E1): every damaged copy is kept — a fourth one is a fourth folder.
 */
class CorruptMoverTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dbBytes = ByteArray(8192) { (it * 31 + 7).toByte() }
    private val walBytes = ByteArray(4096) { (it * 17 + 3).toByte() }
    private val shmBytes = ByteArray(32768) { (it % 251).toByte() }
    private var now = 1_765_008_900_000L // 2025-12-06T08:15:00Z

    private fun phone(): Triple<File, File, File> {
        val dbDir = tmp.newFolder("databases")
        val db = File(dbDir, "kalil.db").apply { writeBytes(dbBytes) }
        File(dbDir, "kalil.db-wal").writeBytes(walBytes)
        File(dbDir, "kalil.db-shm").writeBytes(shmBytes)
        val root = File(tmp.root, "files/corrupt")
        return Triple(db, dbDir, root)
    }

    private fun assertOriginalsUntouched(db: File) {
        assertThat(db.readBytes()).isEqualTo(dbBytes)
        assertThat(File(db.path + "-wal").readBytes()).isEqualTo(walBytes)
        assertThat(File(db.path + "-shm").readBytes()).isEqualTo(shmBytes)
    }

    /** The real disk, with one step made to fail. */
    private open class Faulty : CorruptMover.Disk by CorruptMover.Disk.Real

    @Test
    fun `F70_G1 the database and its side files are copied byte-identical, the marker is set, then the originals go`() {
        val (db, _, root) = phone()
        val result = CorruptMover(root, { now }).moveAside(db) as CorruptMover.Result.Moved
        assertThat(result.dir.parentFile).isEqualTo(root)
        assertThat(result.dir.name).isEqualTo("20251206-081500")
        assertThat(File(result.dir, "kalil.db").readBytes()).isEqualTo(dbBytes)
        assertThat(File(result.dir, "kalil.db-wal").readBytes()).isEqualTo(walBytes)
        assertThat(File(result.dir, "kalil.db-shm").readBytes()).isEqualTo(shmBytes)
        assertThat(CorruptMover.markerAt(File(root, CorruptMover.MARKER))).isEqualTo(now)
        assertThat(result.deleted).isTrue()
        assertThat(db.exists()).isFalse()
        assertThat(File(db.path + "-wal").exists()).isFalse()
        assertThat(File(db.path + "-shm").exists()).isFalse()
    }

    @Test
    fun `F70_I1 a copy that fails leaves every original in place and no marker`() {
        val (db, _, root) = phone()
        val disk = object : Faulty() {
            override fun copy(from: File, to: File) {
                if (from.name.endsWith("-wal")) throw IOException("EIO")
                CorruptMover.Disk.Real.copy(from, to)
            }
        }
        val result = CorruptMover(root, { now }, disk).moveAside(db)
        assertThat(result).isInstanceOf(CorruptMover.Result.Kept::class.java)
        assertOriginalsUntouched(db)
        assertThat(File(root, CorruptMover.MARKER).exists()).isFalse()
    }

    @Test
    fun `F70_I1 a full disk half-way through a copy leaves the original in place`() {
        val (db, _, root) = phone()
        val disk = object : Faulty() {
            override fun copy(from: File, to: File) {
                to.writeBytes(from.readBytes().copyOf(100)) // what fit
                throw IOException("ENOSPC (No space left on device)")
            }
        }
        assertThat(CorruptMover(root, { now }, disk).moveAside(db)).isInstanceOf(CorruptMover.Result.Kept::class.java)
        assertOriginalsUntouched(db)
        assertThat(File(root, CorruptMover.MARKER).exists()).isFalse()
    }

    @Test
    fun `F70_I1 a copy of the wrong size is never trusted`() {
        val (db, _, root) = phone()
        val disk = object : Faulty() {
            override fun copy(from: File, to: File) = to.writeBytes(from.readBytes().copyOf(10)) // silently short
        }
        val result = CorruptMover(root, { now }, disk).moveAside(db) as CorruptMover.Result.Kept
        assertThat(result.step).startsWith("size")
        assertOriginalsUntouched(db)
    }

    @Test
    fun `F70_I1 a marker rename that fails leaves the originals in place`() {
        val (db, _, root) = phone()
        val disk = object : Faulty() {
            override fun writeAndRename(temp: File, target: File, text: String): Boolean = false
        }
        val result = CorruptMover(root, { now }, disk).moveAside(db) as CorruptMover.Result.Kept
        assertThat(result.step).isEqualTo("marker")
        assertOriginalsUntouched(db)
        assertThat(File(root, CorruptMover.MARKER).exists()).isFalse()
    }

    @Test
    fun `F70_I1 a delete that fails still has the copy and the marker - and the database is deleted last`() {
        val (db, _, root) = phone()
        val deleted = mutableListOf<String>()
        val disk = object : Faulty() {
            override fun delete(file: File): Boolean {
                deleted += file.name
                return if (file.name.endsWith("-shm")) false else CorruptMover.Disk.Real.delete(file)
            }
        }
        val result = CorruptMover(root, { now }, disk).moveAside(db) as CorruptMover.Result.Moved
        assertThat(result.deleted).isFalse()
        assertThat(File(result.dir, "kalil.db").readBytes()).isEqualTo(dbBytes)
        assertThat(File(root, CorruptMover.MARKER).isFile).isTrue()
        assertThat(db.readBytes()).isEqualTo(dbBytes) // a side file failed: the database is not deleted either
        assertThat(deleted).doesNotContain("kalil.db")
    }

    @Test
    fun `F70_E1 A-1 a fourth damage is a fourth folder - none deleted, the first marker time kept`() {
        val (db, _, root) = phone()
        val first = now
        repeat(4) {
            db.writeBytes(dbBytes)
            CorruptMover(root, { now }).moveAside(db) as CorruptMover.Result.Moved
            if (it == 1) now += 60_000 // two in the same second, then a minute later
        }
        val dirs = root.listFiles()!!.filter { it.isDirectory }.map { it.name }.sorted()
        assertThat(dirs).containsExactly(
            "20251206-081500",
            "20251206-081500-2",
            "20251206-081600",
            "20251206-081600-2",
        )
        dirs.forEach { assertThat(File(root, "$it/kalil.db").readBytes()).isEqualTo(dbBytes) }
        assertThat(CorruptMover.markerAt(File(root, CorruptMover.MARKER))).isEqualTo(first)
    }

    @Test
    fun `no database file - nothing to move, nothing written`() {
        val root = File(tmp.root, "files/corrupt")
        assertThat(CorruptMover(root).moveAside(File(tmp.root, "none.db"))).isEqualTo(CorruptMover.Result.NoFile)
        assertThat(root.exists()).isFalse()
    }
}
