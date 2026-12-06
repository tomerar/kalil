package app.kalil.data.corrupt

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * 012 FR-W70, A-5 (R71): moves a damaged database aside — never deletes it. The order is the safety:
 * 1. copy `kalil.db` and each of its `-wal`, `-shm`, `-journal` into a new `corrupt/<stamp>/` folder, each synced to
 *    the disk and checked by size;
 * 2. write the marker `corrupt/PENDING` (a temp file, synced, then renamed);
 * 3. only then delete the originals — the side files first, the database last.
 * Any failure before step 3 leaves every original exactly where it was ([Result.Kept]). A marker that already exists
 * is kept as it is: the first damage's time bounds the backup to restore (A-2 e). Nothing here ever deletes a copy
 * (A-1). Plain JVM code (no Android): unit-tested with failures injected through [Disk].
 */
class CorruptMover(
    /** `files/corrupt/`. */
    private val root: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val disk: Disk = Disk.Real,
) {
    sealed interface Result {
        /** The copies are in [dir]; [deleted] = the originals are gone (false: a delete failed — still no loss). */
        data class Moved(val dir: File, val at: Long, val deleted: Boolean) : Result

        /** Something failed before the delete: the originals are untouched. */
        data class Kept(val step: String) : Result

        /** There was no database file to move. */
        data object NoFile : Result
    }

    /** The file system steps, so a test can make each one fail. */
    interface Disk {
        /** Copies [from] to [to] and syncs [to] to the disk. */
        fun copy(from: File, to: File)

        fun size(file: File): Long

        fun mkdirs(dir: File): Boolean

        /** Writes [text] to [temp], syncs it, then renames it to [target]; false = the rename failed. */
        fun writeAndRename(temp: File, target: File, text: String): Boolean

        fun delete(file: File): Boolean

        object Real : Disk {
            override fun copy(from: File, to: File) {
                from.inputStream().use { input ->
                    FileOutputStream(to).use { out ->
                        input.copyTo(out)
                        out.flush()
                        out.fd.sync()
                    }
                }
            }

            override fun size(file: File): Long = file.length()

            override fun mkdirs(dir: File): Boolean = dir.isDirectory || dir.mkdirs()

            override fun writeAndRename(temp: File, target: File, text: String): Boolean {
                FileOutputStream(temp).use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                    out.flush()
                    out.fd.sync()
                }
                return temp.renameTo(target)
            }

            override fun delete(file: File): Boolean = file.delete()
        }
    }

    fun moveAside(db: File): Result {
        if (!db.isFile) return Result.NoFile
        val originals = listOf(db) + SIDE_FILES.map { File(db.path + it) }.filter { it.isFile }
        val at = now()
        val dir = freeDir(at)
        return try {
            copyAndMark(originals, dir, at)?.let { failed -> return Result.Kept(failed) }
            // The side files first: a cut here leaves the damaged database, found again at the next open.
            val deleted = originals.drop(1).map { disk.delete(it) }.all { it } && disk.delete(db)
            Result.Moved(dir, at, deleted)
        } catch (e: IOException) {
            Result.Kept("io ${e.javaClass.simpleName}") // disk full, read error: the originals stay
        } catch (e: SecurityException) {
            Result.Kept("security ${e.javaClass.simpleName}")
        }
    }

    /** Steps 1 and 2; null = done, else the step that failed (nothing deleted). */
    private fun copyAndMark(originals: List<File>, dir: File, at: Long): String? {
        if (!disk.mkdirs(dir)) return "mkdirs"
        for (file in originals) {
            val copy = File(dir, file.name)
            disk.copy(file, copy)
            if (disk.size(copy) != disk.size(file)) return "size ${file.name}"
        }
        val marker = File(root, MARKER)
        val marked = marker.isFile || disk.writeAndRename(File(root, "$MARKER.tmp"), marker, markerText(at, dir))
        return if (marked) null else "marker"
    }

    /** `corrupt/20261206-081500/`, or `-2`, `-3`, … when that second is taken (never over an earlier copy). */
    private fun freeDir(at: Long): File {
        val stem = STAMP.format(Instant.ofEpochMilli(at))
        return generateSequence(1) { it + 1 }
            .map { n -> File(root, if (n == 1) stem else "$stem-$n") }
            .first { !it.exists() }
    }

    companion object {
        const val MARKER = "PENDING"
        val SIDE_FILES = listOf("-wal", "-shm", "-journal")
        private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC)

        fun markerText(at: Long, dir: File): String = "at=$at\ndir=${dir.name}\n"

        /** The marker's time (epoch millis); null when it can't be read. */
        fun markerAt(marker: File): Long? = runCatching {
            marker.readLines().firstOrNull { it.startsWith("at=") }?.removePrefix("at=")?.trim()?.toLong()
        }.getOrNull()
    }
}
