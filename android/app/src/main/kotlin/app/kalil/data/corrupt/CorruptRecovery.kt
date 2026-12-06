package app.kalil.data.corrupt

import android.content.Context
import app.kalil.backup.RestoreChoice
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.core.backup.RestoreList
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

/**
 * 012 FR-W71 (A-2, A-4, A-23): what the recovery screen does. Restore = the existing restore path (Replace) with the
 * folder's newest backup from at or before the damage; success clears the marker. Start over = the first-run restore
 * offer, never a silent wipe. Share = the kept copy, from `files/corrupt/`, never the current database.
 */
class CorruptRecovery
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val restore: RestoreService,
    ) {
        /** The backup the screen restores: [choice] in the folder [uri] (or one of this phone's safety copies). */
        data class Latest(val uri: String, val choice: RestoreChoice)

        private val files: File get() = context.filesDir

        /** A-2 (e): the newest restorable backup exported at or before the damage; null = none (no folder). */
        suspend fun latest(): Latest? {
            val uri = settings.current().backupFolderUri ?: return null
            val choices = restore.listBackups(uri)
            val key = RestoreList.preselect(choices.map { it.entry }, CorruptionState.corruptedAt(files)) ?: return null
            return Latest(uri, choices.first { it.key == key })
        }

        /** Restores [latest] over the fresh database; true = done and the marker is cleared (A-2 f). */
        @Suppress("TooGenericExceptionCaught") // any failure leaves the marker: the screen says so and stays
        suspend fun restore(latest: Latest): Boolean {
            val parsed = restore.parseChoice(latest.uri, latest.choice) ?: return false
            try {
                restore.restore(
                    parsed,
                    RestoreMode.REPLACE,
                    fromFolderUri = latest.uri.takeUnless {
                        latest.choice.fromPhone
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                app.kalil.util.KLog.w(TAG, "restore after damage failed: ${e.javaClass.simpleName}")
                return false
            }
            CorruptionState.clear(files)
            return true
        }

        /**
         * A-23: „התחל מחדש“ (confirmed twice) — onboarding from its first step, which offers a restore; the
         * `DataIntegrity` question is never answered here. The damaged copy stays in `files/corrupt/` (A-1).
         */
        suspend fun startOver() {
            settings.restartOnboarding()
            CorruptionState.clear(files)
        }

        /**
         * A-4: the newest kept copy for the share sheet — `kalil.db`, or a zip of it with its `-wal` when that is not
         * empty (written once, next to them). Null = no copy. Blocking file I/O, run on [Dispatchers.IO].
         */
        suspend fun shareFile(): File? = withContext(Dispatchers.IO) {
            runCatching {
                val dir = CorruptionState.newestCopy(files) ?: return@runCatching null
                val db = File(dir, DB)
                val wal = File(dir, "$DB-wal")
                if (wal.length() <= 0) return@runCatching db
                val zip = File(dir, ZIP)
                if (!zip.isFile) {
                    val tmp = File(dir, "$ZIP.tmp")
                    ZipOutputStream(tmp.outputStream()).use { out ->
                        listOf(db, wal).forEach { f ->
                            out.putNextEntry(ZipEntry(f.name))
                            f.inputStream().use { it.copyTo(out) }
                            out.closeEntry()
                        }
                    }
                    if (!tmp.renameTo(zip)) return@runCatching null
                }
                zip
            }.getOrNull()
        }

        companion object {
            private const val TAG = "KalilCorrupt"
            private const val DB = "kalil.db"
            const val ZIP = "kalil-db.zip"
        }
    }
