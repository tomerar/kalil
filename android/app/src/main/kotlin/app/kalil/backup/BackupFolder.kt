package app.kalil.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException

/**
 * Minimal file operations on the owner's backup folder. Paths are relative and use "/".
 * [SafBackupFolder] is the real one (Storage Access Framework); [FileBackupFolder] is for tests.
 */
interface BackupFolder {
    fun exists(path: String): Boolean

    fun list(dir: String): List<String>

    fun read(path: String): ByteArray?

    /** Creates parent directories; overwrites an existing file. */
    fun write(path: String, bytes: ByteArray)

    fun delete(path: String): Boolean

    /** Renames a file inside its directory. The target name must not exist. */
    fun rename(path: String, newName: String): Boolean
}

class FileBackupFolder(private val root: File) : BackupFolder {
    private fun f(path: String) = File(root, path)

    override fun exists(path: String) = f(path).exists()

    override fun list(dir: String): List<String> = f(dir).list()?.toList().orEmpty()

    override fun read(path: String): ByteArray? = f(path).takeIf { it.isFile }?.readBytes()

    override fun write(path: String, bytes: ByteArray) {
        val file = f(path)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
    }

    override fun delete(path: String) = f(path).delete()

    override fun rename(path: String, newName: String): Boolean {
        val file = f(path)
        return file.renameTo(File(file.parentFile, newName))
    }
}

/** Storage Access Framework folder (persisted tree URI) — survives uninstall (plan.md §1, L2). */
class SafBackupFolder(private val context: Context, treeUri: Uri) : BackupFolder {
    private val root: DocumentFile = DocumentFile.fromTreeUri(context, treeUri)
        ?: throw IOException("Backup folder is not accessible")

    val isAccessible: Boolean get() = root.exists() && root.canWrite()

    private fun find(path: String): DocumentFile? =
        path.split('/').filter { it.isNotEmpty() }.fold(root as DocumentFile?) { dir, name -> dir?.findFile(name) }

    private fun dir(path: String, create: Boolean): DocumentFile? =
        path.split('/').filter { it.isNotEmpty() }.fold(root as DocumentFile?) { parent, name ->
            parent?.findFile(name) ?: if (create) parent?.createDirectory(name) else null
        }

    override fun exists(path: String) = find(path) != null

    override fun list(dir: String): List<String> = dir(dir, create = false)?.listFiles()?.mapNotNull {
        it.name
    }.orEmpty()

    override fun read(path: String): ByteArray? {
        val file = find(path)?.takeIf { it.isFile } ?: return null
        return context.contentResolver.openInputStream(file.uri)?.use { it.readBytes() }
    }

    override fun write(path: String, bytes: ByteArray) {
        val parentPath = path.substringBeforeLast('/', "")
        val name = path.substringAfterLast('/')
        val parent = dir(parentPath, create = true) ?: throw IOException("Cannot create $parentPath")
        val file =
            parent.findFile(name) ?: parent.createFile(MIME_OCTET, name) ?: throw IOException("Cannot create $path")
        // "wt" truncates; SAF providers that ignore it still get a full overwrite of a fresh file.
        val out = context.contentResolver.openOutputStream(file.uri, "wt") ?: throw IOException("Cannot write $path")
        out.use { it.write(bytes) }
    }

    override fun delete(path: String) = find(path)?.delete() ?: false

    override fun rename(path: String, newName: String) = find(path)?.renameTo(newName) ?: false

    companion object {
        // Octet-stream so providers never append ".json"/".txt" to our exact names.
        private const val MIME_OCTET = "application/octet-stream"
    }
}
