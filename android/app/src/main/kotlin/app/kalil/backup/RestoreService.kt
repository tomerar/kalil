package app.kalil.backup

import androidx.room.withTransaction
import app.kalil.core.backup.RestoreList
import app.kalil.core.habits.FastFood
import app.kalil.core.habits.FastLog
import app.kalil.core.habits.FastRow
import app.kalil.data.KalilDatabase
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.food.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What a folder scan found (shown before restoring, so the owner knows what comes back). */
sealed interface ScanResult {
    data class Found(
        val backup: ParsedBackup,
        val sourcePath: String,
        /** kalil-latest.json was damaged and an older valid snapshot was picked instead. */
        val usedFallback: Boolean,
        /** DR-08 (G2): every other app's backup in the same folder (appId, version, exportedAt), newest first. */
        val others: List<FolderBackupWriter.Candidate> = emptyList(),
    ) : ScanResult {
        val meals: Int get() = backup.data.foodEntries.count { it.deletedAt == null }
        val weighIns: Int get() = backup.data.weightEntries.count { it.deletedAt == null }
        val days: Int get() = backup.data.foodEntries.filter {
            it.deletedAt == null
        }.map { it.logicalDay }.distinct().size
    }

    /** Backup made by a newer app: ask the owner to update Kalil; never write to this folder. */
    data object NewerFormat : ScanResult

    data object NotFound : ScanResult

    data object Unreadable : ScanResult

    /** GitHub refused the token (restore from kalil-data, T051). */
    data object Unauthorized : ScanResult
}

/** Restore from the L2 folder (T032, Settings) and from a single file (T033 Import). */
@Singleton
class RestoreService
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val backup: BackupService,
        private val settings: SettingsStore,
        private val folderFactory: BackupFolderFactory,
        private val clock: Clock,
        /** SM-D-10: only to see whether the GitHub key is really missing after a restore. */
        private val secrets: SecretStore? = null,
        /** B1: restored rows carry older stamps; the clock's high-water mark is re-read after every restore. */
        private val writeClock: app.kalil.data.repo.WriteClock? = null,
        /** 011 A-23: after the commit, the changes sheet learns that a restore emptied the history. */
        private val deviceLocal: app.kalil.data.local.DeviceLocalStore? = null,
        /** F1-08: the questions waiting for a closed day point at the data before the restore — dropped after it. */
        private val dayLockAsks: app.kalil.data.journal.DayLockAsks? = null,
        /** F1-08: so do the Undo offers. */
        private val undoEvents: app.kalil.food.UndoEvents? = null,
    ) {
        /** True when the DB already holds the owner's data (e.g. Auto Backup restored it) → ask Replace/Merge. */
        suspend fun hasLocalData(): Boolean =
            db.profileDao().get() != null ||
                db.foodEntryDao().all().isNotEmpty() ||
                db.weightEntryDao().all().isNotEmpty()

        /**
         * NEW-01: anything a Replace would wipe (water alone counts too) → a safety copy is kept first. 009 A-1: live
         * medication-module rows count too (a phone with only module data still keeps a safety copy).
         */
        private suspend fun hasAnyData(): Boolean = hasLocalData() ||
            backup.liveCounts().values.any { it > 0 } ||
            backup.serializer().snapshot().liveModuleRows > 0

        /** Tests only: right before the restored rows are written (R2-02) and right after (R2-03). */
        @Volatile internal var beforeReplace: (suspend () -> Unit)? = null

        @Volatile internal var afterReplace: (suspend () -> Unit)? = null

        /** Tests only (R2-01): right before the safety copies are listed — a latch makes the list slow. */
        @Volatile internal var beforeSafetyList: (suspend () -> Unit)? = null

        /** R3-02: reads one of this phone's safety copies — a test makes it throw as an I/O error would (EIO). */
        @Volatile internal var readSafetyCopy: (File) -> ByteArray = { it.readBytes() }

        /** NEW-11: one restore job at a time (the startup resume, a restore from the UI, the owner's answer). */
        private val jobs = Mutex()

        /** Every app's files in the folder; the newest is suggested, or [pick] (a path from `others`). */
        suspend fun scanFolder(uri: String, pick: String? = null): ScanResult = withContext(Dispatchers.IO) {
            try {
                val serializer = backup.serializer()
                when (val scan = backup.writer(uri, serializer).scan(pick)) {
                    FolderBackupWriter.Scan.NewerFormat -> ScanResult.NewerFormat
                    FolderBackupWriter.Scan.None -> ScanResult.NotFound
                    is FolderBackupWriter.Scan.Found -> ScanResult.Found(
                        serializer.parse(scan.json),
                        scan.path,
                        usedFallback = scan.corruptLatest,
                        others = scan.others,
                    )
                }
            } catch (_: IOException) {
                ScanResult.Unreadable
            } catch (_: SecurityException) {
                ScanResult.Unreadable
            }
        }

        /**
         * T462 (DR-08): every backup in the folder [uri] — each app's latest, daily/, kalil-previous-*,
         * restore-safety/ —
         * and this phone's own safety copies, newest exportedAt first (`:core` [RestoreList]); a newer-format file is
         * listed but can't be chosen; damaged files are left out. Read-only: nothing is written or adopted. Empty = no
         * backup there (or the folder can't be read).
         */
        suspend fun listBackups(uri: String): List<RestoreChoice> = withContext(Dispatchers.IO) {
            val serializer = backup.serializer()
            // One file at a time: only what the list shows is kept, never the files themselves. V1-05: a file that
            // can't be read (provider error, gone meanwhile) is skipped — the others are still listed, nothing throws.
            val folder = try {
                backup.writer(uri, serializer).let { w ->
                    w.backups().mapNotNull { path -> readable { w.bytes(path)?.let { choice(serializer, path, it) } } }
                }
            } catch (_: IOException) {
                emptyList()
            } catch (_: SecurityException) {
                emptyList()
            }
            val phone = safetyCopies().mapNotNull { c ->
                readable {
                    File(safetyDir(), c.name).takeIf { it.isFile }
                        ?.let { choice(serializer, PHONE + c.name, readSafetyCopy(it)) }
                }
            }
            val choices = folder + phone
            val order = RestoreList.order(choices.map { it.entry }).map { it.key }
            val byKey = choices.associateBy { it.key }
            order.map { byKey.getValue(it) }
        }

        /** V1-05: one file of the restore list; null when reading or checking it failed in any way. */
        @Suppress("TooGenericExceptionCaught") // a listing must survive whatever one file throws
        private inline fun readable(read: () -> RestoreChoice?): RestoreChoice? = try {
            read()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        private fun choice(serializer: BackupSerializer, key: String, bytes: ByteArray): RestoreChoice? {
            val text = String(bytes, Charsets.UTF_8)
            val parsed = try {
                serializer.parse(text)
            } catch (e: BackupException) {
                if (e.reason != BackupException.Reason.NEWER_FORMAT) return null
                val meta = serializer.peek(text) ?: return null
                return RestoreChoice(key, meta, records = null)
            }
            return RestoreChoice(key, parsed.meta, parsed.data.recordCount)
        }

        /** T462: the chosen backup, parsed for the usual Merge / Replace confirm; null = gone, damaged or newer. */
        suspend fun parseChoice(uri: String, choice: RestoreChoice): ParsedBackup? = withContext(Dispatchers.IO) {
            if (choice.newerFormat) return@withContext null
            runCatching {
                if (choice.fromPhone) {
                    parseSafetyCopy(choice.key.removePrefix(PHONE))
                } else {
                    val serializer = backup.serializer()
                    backup.writer(uri, serializer).bytes(choice.key)?.let {
                        serializer.parse(String(it, Charsets.UTF_8))
                    }
                }
            }.getOrNull()
        }

        /** Parses a single backup file (manual Import). Throws [BackupException] with a reason. */
        suspend fun parseFile(text: String): ParsedBackup = BackupIo.cpu { backup.serializer().parse(text) } // FR-L54

        /**
         * Restores in one transaction. Before a Replace over existing data, a safety snapshot of the
         * current data is kept (review US2 #8). Restoring from a folder also brings photos back and
         * marks that folder as this install's backup folder. Throws on database errors (callers show
         * a friendly message; nothing is changed because the transaction rolls back).
         */
        suspend fun restore(
            parsed: ParsedBackup,
            mode: RestoreMode,
            fromFolderUri: String? = null,
            /** GitHub restore (T051): this repo is saved and adopted as part of the same restore (SM-D-11). */
            adoptRepo: String? = null,
        ): RestoreReport = jobs.withLock {
            // NEW-11: one job at a time — a restore from the UI waits for the startup resume to finish.
            val job = PendingRestore(UUID.randomUUID().toString(), mode, fromFolderUri, adoptRepo, mark = highWater())
            // G7 / SM-D-11: work from our own copy, so a restore cut short resumes at the next start.
            savePending(parsed.raw.ifEmpty { null }, job)
            mutableHeld.value = false // a new restore replaces one that waited for him
            checkNotNull(run(parsed, job, keepSafety = true, reported = true)) // no mark to keep: never held
        }

        /**
         * 009 A-13: after a GitHub restore (which never carries the module), the folder's newest backup may hold his
         * module data — merged back, the module's tables only. Nothing else in the phone changes.
         */
        suspend fun restoreModuleOnly(parsed: ParsedBackup): RestoreReport = jobs.withLock {
            val report = backup.dataMutex.withLock("restore-module") {
                backup.serializer().restore(parsed, RestoreMode.MERGE, onlyModule = true)
            }
            dropSessionState()
            restoredEvents.tryEmit(Unit)
            report
        }

        /** F1-08 (H1-5): the waiting closed-day questions and Undo offers pointed at the data before the restore. */
        private fun dropSessionState() {
            dayLockAsks?.clear()
            undoEvents?.clear()
        }

        /**
         * App start: a restore that was cut short (process death, the screen closed) finishes from its copy — but only
         * over the data it was started on (NEW-01). If anything was written since, a Merge still resumes (newer edits
         * win), while a Replace never wipes it: his current data is kept as a safety copy and the job waits for his
         * answer ([held], [finishHeld] / [discardHeld]).
         */
        suspend fun resumePending(): RestoreReport? = jobs.withLock {
            val (job, raw) = readPending() ?: return@withLock null.also { mutableHeld.value = false }
            val parsed = runCatching { parseFile(raw) }.getOrElse {
                clearPending(job.id) // unreadable copy: nothing can be resumed
                mutableHeld.value = false
                return@withLock null
            }
            resume(job, parsed)
        }

        /** What a resumed job needs, from how far it got (NEW-01, R2-02, R2-03). */
        private suspend fun resume(job: PendingRestore, parsed: ParsedBackup): RestoreReport? {
            val now = highWater()
            return when {
                // The data went in before the cut: only the steps after the lock are left.
                job.applied != null -> null.also { finish(job, safetyJson = null) }
                // R2-03 / R3-02: committed, then cut before `applied` was saved. The marker row was written in the
                // restore's own transaction, so it says "committed" whatever was written since (a high-water match
                // could not: a later write hid a commit, and a rolled-back Merge of older rows looked committed).
                RestoreMarker.read(db) == job.id -> null.also { finishApplied(parsed, job) }
                job.held -> null.also { mutableHeld.value = true }
                // R2-02: the mark is checked again inside the Replace's own transaction (a startup write may land).
                job.mode == RestoreMode.MERGE || now == job.mark -> run(
                    parsed,
                    job,
                    keepSafety = job.mode == RestoreMode.REPLACE && !job.safety,
                    reported = false,
                    expectMark = job.mark.takeIf { job.mode == RestoreMode.REPLACE },
                )
                else -> null.also { hold(job) }
            }
        }

        /** The owner answered "Finish the restore": a fresh safety copy of today's data first, then the Replace. */
        suspend fun finishHeld(): RestoreReport? = jobs.withLock {
            val (job, raw) = readPending()?.takeIf { it.first.held } ?: return@withLock null
            val parsed = runCatching { parseFile(raw) }.getOrElse {
                clearPending(job.id)
                mutableHeld.value = false
                return@withLock null
            }
            run(parsed, job.copy(held = false), keepSafety = true, reported = true)
        }

        /** The owner answered "Keep my current data" (a user cancel): the job is gone for good. */
        suspend fun discardHeld() = jobs.withLock {
            readPending()?.let { clearPending(it.first.id) }
            mutableHeld.value = false
        }

        /** R2-03: the Replace committed before the cut — its idempotent after-restore steps run again, then finish. */
        private suspend fun finishApplied(parsed: ParsedBackup, job: PendingRestore) {
            val folder = job.fromFolderUri ?: settings.current().backupFolderUri
            val folderChecksum = folder?.let { backup.folderChecksum(it) }
            try {
                backup.dataMutex.withLock("restore-finish") {
                    afterRestoreLocked(parsed, job, folder, folderChecksum)
                    updatePending(job.copy(applied = highWater()))
                }
            } catch (_: DataMutexTimeout) {
                return // busy: the next start tries again
            }
            finish(job, safetyJson = null)
        }

        /** NEW-01: the database changed since the job was saved — keep his data, then wait for his answer. */
        private suspend fun hold(job: PendingRestore) {
            var json: String? = null
            try {
                backup.dataMutex.withLock("restore-hold") {
                    if (hasAnyData()) json = backup.exportJson().also { keepSafetySnapshot(it) }
                }
            } catch (_: DataMutexTimeout) {
                return // busy: the next start tries again; nothing was applied
            }
            json?.let { copySafetyToFolder(it) }
            updatePending(job.copy(held = true, safety = true))
            mutableHeld.value = true
        }

        /**
         * [expectMark] (a resumed Replace, R2-02): the high-water mark the job may still be applied over — read again
         * inside the Replace's own transaction; if anything was written since, nothing is applied and the job is held.
         * Null when the owner restores from the screen or answered "Finish the restore".
         */
        private suspend fun run(
            parsed: ParsedBackup,
            job: PendingRestore,
            keepSafety: Boolean,
            /** The owner sees this attempt's failure: then the job is dropped, never applied later (NEW-01). */
            reported: Boolean,
            expectMark: Long? = null,
        ): RestoreReport? {
            val folder = job.fromFolderUri ?: settings.current().backupFolderUri
            // SAF reads before the lock (G7): the folder file this restore adopts.
            val folderChecksum = folder?.let { backup.folderChecksum(it) }
            val legacyCutoff = settings.legacyFastsMarkedAt() // read before the transaction (B5), R3-05
            var safetyJson: String? = null
            val report = try {
                backup.dataMutex.withLock("restore") {
                    // R3-07: once the lock is his, the restore runs to its end — Back after the commit never leaves the
                    // after-restore steps for the next cold start (only waiting for the lock can be cancelled).
                    withContext(NonCancellable) {
                        val applied = replaceAtomically(parsed, job, keepSafety, expectMark, legacyCutoff)
                            ?: return@withContext null
                        safetyJson = applied.safetyJson
                        afterReplace?.invoke()
                        afterRestoreLocked(parsed, job, folder, folderChecksum)
                        updatePending(applied.job.copy(applied = highWater()))
                        applied.report
                    }
                }
            } catch (e: DataMutexTimeout) {
                // B20 + NEW-01: the screen says it failed → dropped; at a cold start it stays and is tried again.
                if (reported) clearPending(job.id)
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                // Cut short (screen closed, process dying): the copy stays and the next start resumes it — over the
                // same data only (NEW-01). Any other failure rolled the transaction back: nothing to resume.
                if (kotlin.coroutines.coroutineContext.isActive) clearPending(job.id)
                throw e
            }
            if (report == null) {
                hold(job) // R2-02: written to since the job was saved — his data is kept, the job waits for him
                return null
            }
            withContext(NonCancellable) { finish(job, safetyJson) } // R3-07: the data is in; finish it too
            return report
        }

        /** What [replaceAtomically] committed: the report, the safety copy taken in it and the job as saved. */
        private class Applied(val report: RestoreReport, val safetyJson: String?, val job: PendingRestore)

        /**
         * R2-02: the check, the safety copy and the restore in ONE Room transaction. Room serializes every writer, so
         * no write can land between them: whatever a Replace wipes is in the safety copy taken in this transaction (or
         * in the earlier one at [expectMark], when nothing changed since). Null = the database moved past
         * [expectMark]: nothing was written. R3-02: the [RestoreMarker] row with the job id commits with the restored
         * rows, so a cut after the commit is recognised at the next start (and a rollback never looks committed).
         */
        private suspend fun replaceAtomically(
            parsed: ParsedBackup,
            job: PendingRestore,
            keepSafety: Boolean,
            expectMark: Long?,
            legacyCutoff: Long?,
        ): Applied? = db.withTransaction {
            if (expectMark != null && highWater() != expectMark) return@withTransaction null
            var current = job
            var json: String? = null
            if (keepSafety && job.mode == RestoreMode.REPLACE && hasAnyData()) {
                json = backup.exportJson().also { keepSafetySnapshot(it) }
                current = job.copy(safety = true)
            }
            beforeReplace?.invoke()
            val r = backup.serializer().restore(parsed, job.mode)
            // 008 D-75: a restored PENDING entry stays PENDING — a photo waiting for details (the sweep is retired).
            legacyCutoff?.let { settleRestoredFasts(parsed, it) }
            RestoreMarker.write(db, job.id)
            updatePending(current)
            Applied(r, json, current)
        }

        /**
         * R3-05 (replaces R2-05's global cut-off move, which mixed restores fought over): inside the restore's
         * transaction, every fast-log row this restore brought in says what it is, and the install's cut-off stays
         * where T445's one-time re-encoding put it. A 1.3 backup's hand ends are re-encoded explicitly
         * ([FastLog.markLegacyHandEnds], as the one-time pass did on this phone), then every restored row stamped
         * before [cutoff] is stamped after it, so the 1.3 heuristic never reads it again. Rows a Merge kept from this
         * phone are not touched. Only once the cut-off exists: before it, the one-time pass still covers every row.
         */
        private suspend fun settleRestoredFasts(parsed: ParsedBackup, cutoff: Long) {
            val restored = parsed.data.fastLogs.associate { it.id to it.updatedAt }
            if (restored.isEmpty()) return
            val dao = db.fastLogDao()
            val mine = dao.all().filter { it.deletedAt == null && restored[it.id] == it.updatedAt }
            val handEnds = if (parsed.meta.formatVersion < FORMAT_1_4) {
                val rows = mine.map { FastRow(it.id, it.kind, it.startAt, it.plannedEndAt, it.actualEndAt, it.status) }
                val eaten = db.foodEntryDao().loggedTimesSince(Long.MIN_VALUE).map { FastFood(it, 0) }
                FastLog.markLegacyHandEnds(rows, eaten).associateBy { it.id }
            } else {
                emptyMap()
            }
            mine.filter { it.id in handEnds || it.updatedAt < cutoff }.forEach { row ->
                val at = writeClock?.stamp(row.updatedAt, cutoff - 1)
                    ?: maxOf(clock.millis(), row.updatedAt + 1, cutoff)
                val planned = handEnds[row.id]?.plannedEndAt ?: row.plannedEndAt
                dao.upsert(row.copy(plannedEndAt = planned, updatedAt = at))
            }
        }

        /** After the lock: SAF and UI work, then the job is done. */
        private suspend fun finish(job: PendingRestore, safetyJson: String?) {
            try {
                safetyJson?.let { json -> copySafetyToFolder(json) }
                job.fromFolderUri?.let { restorePhotos(it) }
                applyLanguage()
            } finally {
                runCatching { RestoreMarker.clear(db, job.id) } // `applied` is saved: the marker is not needed (R3-02)
                runCatching { deviceLocal?.markJournalReset(clock.millis()) } // A-23: after the commit
                clearPending(job.id)
                dropSessionState()
                mutableHeld.value = false
                // The data is restored: the app re-arms every alarm from it, even if a later step failed (QA C2-1).
                restoredEvents.tryEmit(Unit)
            }
        }

        /** NEW-01: the database's write high-water mark (B1) — any later write moves it. */
        private suspend fun highWater(): Long =
            app.kalil.data.repo.WriteClock.databaseHighWater(db).read()

        /** Every settings step of a restore, idempotent, while DataMutex is held (no network or SAF I/O). */
        private suspend fun afterRestoreLocked(
            parsed: ParsedBackup,
            job: PendingRestore,
            folder: String?,
            folderChecksum: String?,
        ) {
            parsed.data.settings?.let { settings.applyPortable(it) }
            parsed.data.appearance?.let { settings.applyAppearance(it) }
            // G3: restoring this app's own folder file adopts it (adoptedFromChecksum), so the next backup may write;
            // restoring from that very folder also makes it this install's folder. NEW-02: any other source (another
            // app's or a daily file, an import, GitHub) adopts nothing — the first write keeps this app's file as a
            // kalil-previous copy (or asks, G3).
            if (folder != null) {
                val own = folderChecksum != null && parsed.meta.checksum == folderChecksum
                backup.local.adoptFolder(job.fromFolderUri, folderChecksum.takeIf { own })
                if (!own && folderChecksum != null) backup.local.forcePreserve(folder)
            }
            // NEW-03: a backup that read its snapshot before this restore never commits after it.
            backup.local.bumpRestoreEpoch()
            job.fromFolderUri?.let { settings.setBackupFolder(it) }
            job.adoptRepo?.let { repo ->
                settings.setDataRepo(repo)
                backup.local.adopt(repo) // this phone now holds GitHub's data → it may push
            }
            if (db.profileDao().get() != null) settings.setOnboardingDone(true)
            // SM-D-07 (G8): after every restore everything is pushed again; nothing old stays on GitHub.
            backup.local.clearPushCursors()
            // SM-D-08: the restored data is the new baseline — a smaller Replace never pauses backups.
            backup.local.setLastBackupCounts(backup.liveCounts())
            // B1: the write clock re-reads its high-water mark first, so every later stamp is newer than the restore.
            writeClock?.reload()
            // SM-D-10: secrets never travel (research D8) — Today asks only for a key that is really missing.
            val repo = settings.current().dataRepo
            settings.setKeysPrompt(repo != null && secrets?.get(SecretKey.GITHUB_TOKEN) == null)
        }

        /** F02 R1: the restored language applies at once. */
        private suspend fun applyLanguage() {
            val profile = db.profileDao().get() ?: return
            val lang = if (profile.language == app.kalil.core.model.Language.HE) {
                app.kalil.i18n.AppLanguage.HEBREW
            } else {
                app.kalil.i18n.AppLanguage.ENGLISH
            }
            withContext(Dispatchers.Main.immediate) { app.kalil.i18n.AppLanguage.apply(lang) }
        }

        /**
         * What a restore needs to resume: the mode and where it came from; the backup text is beside it
         * (`backup-<id>.json`). NEW-11: each job has an [id], so a job only ever clears its own files.
         */
        private data class PendingRestore(
            val id: String,
            val mode: RestoreMode,
            val fromFolderUri: String?,
            val adoptRepo: String?,
            /** NEW-01: the database's write high-water mark when the job was saved; null = unknown (older job). */
            val mark: Long?,
            /** The high-water mark the restored data left: the data is in, only the steps after the lock are left. */
            val applied: Long? = null,
            /** A safety copy of the data before it was kept for this job. */
            val safety: Boolean = false,
            /** NEW-01: the data changed since; the job waits for the owner's answer. */
            val held: Boolean = false,
        )

        private fun pendingDir() = File(backup.photosRoot().parentFile, PENDING_DIR)

        private fun jsonFile(dir: File, id: String) = File(dir, if (id.isEmpty()) PENDING_JSON else "backup-$id.json")

        private suspend fun savePending(raw: String?, job: PendingRestore) = withContext(Dispatchers.IO) {
            if (raw == null) return@withContext // built in code (tests): nothing to resume from
            val dir = pendingDir().apply { mkdirs() }
            val json = jsonFile(dir, job.id)
            File(json.path + ".tmp").apply { writeText(raw) }.renameTo(json)
            writeJob(dir, job)
            // An older job's text (replaced by this one) is not needed any more.
            dir.listFiles().orEmpty().filter {
                it.name.endsWith(".json") && it.name != json.name
            }.forEach { it.delete() }
        }

        /** Rewrites the job file — only while it is still this job's (NEW-11). */
        private suspend fun updatePending(job: PendingRestore) = withContext(Dispatchers.IO) {
            val dir = pendingDir()
            if (readJobId(dir) == job.id) writeJob(dir, job)
        }

        private fun writeJob(dir: File, job: PendingRestore) {
            val props = java.util.Properties().apply {
                setProperty("id", job.id)
                setProperty("mode", job.mode.name)
                job.fromFolderUri?.let { setProperty("folder", it) }
                job.adoptRepo?.let { setProperty("repo", it) }
                job.mark?.let { setProperty("mark", it.toString()) }
                job.applied?.let { setProperty("applied", it.toString()) }
                if (job.safety) setProperty("safety", "1")
                if (job.held) setProperty("held", "1")
            }
            val tmp = File(dir, "$PENDING_JOB.tmp")
            tmp.outputStream().use { props.store(it, null) }
            tmp.renameTo(File(dir, PENDING_JOB))
        }

        private fun loadJob(dir: File): java.util.Properties? = File(dir, PENDING_JOB).takeIf { it.isFile }
            ?.let { f -> java.util.Properties().apply { f.inputStream().use { load(it) } } }

        private fun readJobId(dir: File): String? = loadJob(dir)?.let { it.getProperty("id").orEmpty() }

        private suspend fun readPending(): Pair<PendingRestore, String>? = withContext(Dispatchers.IO) {
            val dir = pendingDir()
            val p = loadJob(dir) ?: return@withContext null
            val id = p.getProperty("id").orEmpty()
            val raw = jsonFile(dir, id).takeIf { it.isFile }?.readText() ?: return@withContext null
            val mode = RestoreMode.entries.firstOrNull { it.name == p.getProperty("mode") } ?: return@withContext null
            PendingRestore(
                id = id,
                mode = mode,
                fromFolderUri = p.getProperty("folder"),
                adoptRepo = p.getProperty("repo"),
                mark = p.getProperty("mark")?.toLongOrNull(),
                applied = p.getProperty("applied")?.toLongOrNull(),
                safety = p.getProperty("safety") == "1",
                held = p.getProperty("held") == "1",
            ) to raw
        }

        /** NEW-11: deletes the pending job only when it is [id]'s — never a newer restore's copy. */
        private suspend fun clearPending(id: String) = withContext(Dispatchers.IO) {
            val dir = pendingDir()
            if (readJobId(dir) != id) return@withContext
            File(dir, PENDING_JOB).delete()
            jsonFile(dir, id).delete()
            mutableHeld.value = false // R2-04: wherever a job is cleared, no banner offers it any more
        }

        /** Also in the backup folder: an uninstall deletes the app's own files (U-S-17). SAF: never under the lock. */
        private suspend fun copySafetyToFolder(json: String) = withContext(Dispatchers.IO) {
            val name = lastSafetyName ?: return@withContext
            settings.current().backupFolderUri?.let { uri ->
                runCatching { folderFactory.open(uri).write("$SAFETY_DIR/$name", json.toByteArray()) }
            }
        }

        @Volatile private var lastSafetyName: String? = null

        /**
         * files/restore-safety/kalil-before-restore-<stamp>[-n].json. Never removed automatically (review: trying
         * copies one by one must not lose the oldest) — the owner deletes them in Settings › Backups.
         */
        private suspend fun keepSafetySnapshot(json: String) = withContext(Dispatchers.IO) {
            val dir = safetyDir().apply { mkdirs() }
            val stamp = STAMP.format(clock.instant().atZone(java.time.ZoneOffset.UTC))
            val file = generateSequence(0) { it + 1 }
                .map { n ->
                    File(
                        dir,
                        if (n ==
                            0
                        ) {
                            "kalil-before-restore-$stamp.json"
                        } else {
                            "kalil-before-restore-$stamp-$n.json"
                        },
                    )
                }
                .first { !it.exists() }
            File(file.path + ".tmp").apply { writeText(json) }.renameTo(file)
            lastSafetyName = file.name // copied into the backup folder once the lock is released
        }

        private fun safetyDir() = File(backup.photosRoot().parentFile, SAFETY_DIR)

        /** T256 (A9): the safety copies kept before each Replace restore, newest first. */
        suspend fun safetyCopies(): List<SafetyCopy> = withContext(Dispatchers.IO) {
            beforeSafetyList?.invoke()
            safetyDir().listFiles().orEmpty().filter { SAFETY_NAME.matches(it.name) }
                .sortedWith(compareByDescending<File> { it.lastModified() }.thenByDescending { it.name })
                .map { SafetyCopy(it.name, it.lastModified(), it.length()) }
        }

        /** Parses one safety copy for the usual Merge / Replace dialog; null = not one of ours or unreadable. */
        suspend fun parseSafetyCopy(name: String): ParsedBackup? = withContext(Dispatchers.IO) {
            if (!SAFETY_NAME.matches(name)) return@withContext null
            val file = File(safetyDir(), name).takeIf { it.isFile } ?: return@withContext null
            runCatching { parseFile(file.readText()) }.getOrNull()
        }

        /** Deletes one safety copy (the owner confirmed in the dialog). */
        suspend fun deleteSafetyCopy(name: String): Boolean = withContext(Dispatchers.IO) {
            SAFETY_NAME.matches(name) && File(safetyDir(), name).delete()
        }

        /** Copies photos/yyyy/MM/<id>.jpg from the folder back into the app (missing ones only). */
        private suspend fun restorePhotos(uri: String) = withContext(Dispatchers.IO) {
            runCatching {
                val folder = folderFactory.open(uri)
                val root = backup.photosRoot()
                val base = FolderBackupWriter.PHOTOS_DIR
                for (year in folder.list(base)) {
                    for (month in folder.list("$base/$year")) {
                        folder.list("$base/$year/$month")
                            .filter {
                                // F1-01: only names that are a photo path the app writes (no `..`, no separators).
                                PhotoStore.isSafePath("$base/$year/$month/$it") &&
                                    !File(root, "$year/$month/$it").exists()
                            }
                            .forEach { name ->
                                folder.read("$base/$year/$month/$name")?.let { bytes ->
                                    val target = File(root, "$year/$month/$name")
                                    target.parentFile?.mkdirs()
                                    File(target.path + ".tmp").apply { writeBytes(bytes) }.renameTo(target)
                                }
                            }
                    }
                }
            }
        }

        companion object {
            /**
             * Fired after every restore; KalilApplication re-arms reminders, fasting, movement and Claude alarms.
             * DROP_OLDEST: "restored" is a signal; a slow collector must never make tryEmit fail for the others
             * (a full buffer dropped the event — a full-suite-only test failure in the 1.8.1 gate).
             */
            val restoredEvents = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(
                extraBufferCapacity = 1,
                onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
            )

            private val mutableHeld = MutableStateFlow(false)

            /** NEW-01: true while a cut-short Replace waits for his answer (Today banner, Settings › Backups). */
            val held: StateFlow<Boolean> = mutableHeld.asStateFlow()
            const val SAFETY_DIR = "restore-safety"

            /** T462: the key of a phone safety copy in the restore list (a folder file's key is its path). */
            const val PHONE = "phone:"

            /** files/restore-pending/: the source of a restore in progress (G7, SM-D-11). */
            const val PENDING_DIR = "restore-pending"
            private const val PENDING_JSON = "backup.json"
            private const val PENDING_JOB = "job.properties"

            /** backup-format v2 = Kalil 1.4: every fast-log row says what it is (R2-05). */
            private const val FORMAT_1_4 = 2
            private val SAFETY_NAME = Regex("kalil-before-restore-[0-9]{8}-[0-9]{6}(-[0-9]{1,4})?\\.json")
            private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        }
    }

/** A safety copy of the data, written just before a Replace restore. */
data class SafetyCopy(val name: String, val createdAt: Long, val bytes: Long)

/**
 * T462 (DR-08): one backup in the restore list. [key] = its path in the folder, or [RestoreService.PHONE] + the name
 * of one of this phone's safety copies. [records] = null for a newer-format file (it can't be read here).
 */
data class RestoreChoice(val key: String, val meta: BackupMeta, val records: Int?) {
    val newerFormat: Boolean get() = records == null
    val fromPhone: Boolean get() = key.startsWith(RestoreService.PHONE)

    /** V1-06: a safety copy (this phone's, or `restore-safety/` in the folder), an earlier copy, or a backup. */
    val kind: RestoreList.Kind
        get() = when {
            fromPhone || key.startsWith(RestoreService.SAFETY_DIR + "/") -> RestoreList.Kind.SAFETY
            key.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) -> RestoreList.Kind.EARLIER
            else -> RestoreList.Kind.REGULAR
        }
    val entry: RestoreList.Entry
        get() = RestoreList.Entry(
            key,
            RestoreList.millis(meta.exportedAt),
            newerFormat,
            meta.checksum.ifEmpty { null },
            kind,
            meta.appId.ifEmpty { null },
            meta.installId,
        )
}
