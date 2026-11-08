package app.kalil.sync

import java.io.File

/**
 * Per-install permission to write to a data repo (review H1). Stored in `noBackupFilesDir`, so
 * Android backup can never restore it onto an install whose data may be older: a fresh or
 * restored install only pushes after it restored from GitHub, found no data there, or the owner
 * explicitly chose to replace what's on GitHub.
 */
class SyncAdoption(private val dir: File) {
    fun isAdopted(repo: String): Boolean = file(repo).exists()

    fun adopt(repo: String) {
        dir.mkdirs()
        file(repo).writeText("1")
    }

    private fun file(repo: String) = File(dir, "sync-adopted-" + repo.lowercase().replace(Regex("[^a-z0-9._-]"), "_"))
}
