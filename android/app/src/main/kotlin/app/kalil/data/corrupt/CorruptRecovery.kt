package app.kalil.data.corrupt

import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
        private val local: app.kalil.data.local.DeviceLocalStore,
    ) {
        /** The backup the screen restores: [choice] in the folder [uri] (or one of this phone's safety copies). */
        data class Latest(val uri: String, val choice: RestoreChoice)

        private val files: File get() = context.filesDir

        /** T634 R-4: whether a backup folder is chosen at all (the screen says which reason disables restore). */
        suspend fun hasFolder(): Boolean = settings.current().backupFolderUri != null

        /**
         * A-2 (e): the newest restorable backup exported at or before the damage; null = none (no folder). BUG-178: in
         * a shared folder, this install's (then this app's) own file wins over another app's newer one.
         */
        suspend fun latest(): Latest? {
            val uri = settings.current().backupFolderUri ?: return null
            val choices = restore.listBackups(uri)
            val key = RestoreList.preselect(
                choices.map { it.entry },
                CorruptionState.corruptedAt(files),
                app.kalil.BuildConfig.APPLICATION_ID,
                local.installId(),
            ) ?: return null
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
         * BUG-177: the data repo is unadopted (repo and key kept), so the near-empty phone never pushes over GitHub's
         * snapshot — the next push asks Restore or Replace again (SM-D-05).
         */
        suspend fun startOver() {
            local.unadoptAll()
            local.clearPushCursors()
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

        /**
         * T634 R-1 (D-79, question #22, the safer option): „שתף עותק לבדיקה“ is offered only when the newest kept copy
         * can be read and says the medication module is off with no live medication row. A copy that can't be read
         * (the usual case for a damaged file) counts as "on": the raw file may still hold module data in clear. The
         * check runs on a scratch copy in `cache/`, so the kept copy is never opened (no `-shm` written next to it).
         */
        suspend fun shareAllowed(): Boolean = withContext(Dispatchers.IO) {
            val dir = CorruptionState.newestCopy(files) ?: return@withContext false
            val scratch = File(context.cacheDir, "corrupt-check").apply { deleteRecursively() }
            try {
                runCatching {
                    scratch.mkdirs()
                    val db = File(dir, DB).copyTo(File(scratch, DB))
                    File(dir, "$DB-wal").takeIf { it.length() > 0 }?.copyTo(File(scratch, "$DB-wal"))
                    !holdsMedication(db)
                }.getOrDefault(false)
            } finally {
                scratch.deleteRecursively()
            }
        }

        companion object {
            private const val TAG = "KalilCorrupt"
            private const val DB = app.kalil.data.KalilDatabase.NAME
            const val ZIP = "kalil-db.zip"

            /** The module's data tables (009): any live row means the file holds medication data. */
            private val MED_DATA = listOf("medication", "med_dose", "med_side_effect", "med_task")
            private const val MODULE_ON = "SELECT COUNT(*) FROM med_settings WHERE enabled = 1 AND deletedAt IS NULL"

            /** Never Android's default handler: it deletes a file it finds corrupt (010 A-25). */
            private val KEEP_FILE = android.database.DatabaseErrorHandler { }

            /**
             * True when [db] says the module is on or holds a live medication row; throws when it can't be read (the
             * caller then treats it as on). A database from before 009 has no module tables: false.
             */
            internal fun holdsMedication(db: File): Boolean =
                SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READONLY, KEEP_FILE).use { d ->
                    fun count(sql: String): Long = d.rawQuery(sql, null).use { c ->
                        if (c.moveToFirst()) c.getLong(0) else 0L
                    }
                    val tables = d.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { c ->
                        buildSet { while (c.moveToNext()) add(c.getString(0)) }
                    }
                    val on = "med_settings" in tables && count(MODULE_ON) > 0
                    on ||
                        MED_DATA.filter { it in tables }
                            .any { count("SELECT COUNT(*) FROM $it WHERE deletedAt IS NULL") > 0 }
                }
        }
    }
