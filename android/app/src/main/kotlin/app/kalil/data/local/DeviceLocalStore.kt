package app.kalil.data.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.util.Properties
import java.util.UUID

/** The ≤ 1.3 values that lived in the settings DataStore (which travels in Auto Backup). */
data class LegacyDeviceLocal(
    val adoptedFolder: String? = null,
    val lastPush: Long? = null,
    val lastSnapshotPush: Long? = null,
    val backupCounts: Map<String, Int> = emptyMap(),
    val deviceId: String? = null,
) {
    /** Keys only ≤ 1.3 writes: one of them present = data from a 1.3 install (B6). */
    val present: Boolean
        get() = adoptedFolder != null || lastSnapshotPush != null || backupCounts.isNotEmpty() || deviceId != null
}

/** Where the legacy values come from (SettingsStore) and whether the package was updated in place. */
interface LegacySource {
    suspend fun read(): LegacyDeviceLocal

    /** Removes the legacy keys; [fresh] also forgets the push time (a fresh install never pushed). */
    suspend fun clear(fresh: Boolean)

    /** PackageInfo.lastUpdateTime > firstInstallTime: an update over an existing install, not a (re)install. */
    fun isPackageUpdate(): Boolean

    object None : LegacySource {
        override suspend fun read() = LegacyDeviceLocal()

        override suspend fun clear(fresh: Boolean) = Unit

        override fun isPackageUpdate() = false
    }
}

/**
 * Install-specific state (G4, B11: `SyncAdoption` generalised). Lives in `noBackupFilesDir`, so Android backup
 * can never bring it back onto an install whose data may be older (SM-D-01): the adopted folder and repo, push
 * cursors, lastBackupCounts, installId, deviceId and adoptedFromChecksum.
 *
 * One-time copy from the DataStore only on a real upgrade (B6: no installId yet AND a ≤ 1.3 key present AND the
 * package was updated in place); otherwise the old keys are deleted. Reads and writes are small file operations
 * behind a JVM lock, never a coroutine Mutex, so a caller inside a Room transaction can't deadlock (B5).
 *
 * R2-02: the Snap loop stats and the handoff keys are in a second noBackup file ([LOOP_FILE]) with its own lock, so a
 * write on every Snap never rewrites the install identity; both files are fsynced before the rename.
 */
@Suppress("TooManyFunctions") // one small key/value store; splitting it would scatter install-specific state
class DeviceLocalStore(private val dir: File, private val legacy: LegacySource = LegacySource.None) {
    @Volatile private var initialised = false

    @Volatile private var loopMoved = false

    /** Tests only (R2-07): runs before every loop-file read — a latch makes the cold-start flag read slow. */
    @Volatile internal var beforeLoopRead: (() -> Unit)? = null

    /** R2-02: the loop file's own lock — a stats write never waits for, or rewrites, the install identity. */
    private val loopLock = Any()

    private val version = MutableStateFlow(0)

    /** Bumps on every write, so a UI can re-derive state (e.g. SyncState) that depends on this store. */
    val changes: StateFlow<Int> = version

    /**
     * Runs the one-time init/migration; every reader calls it first. NEW-05 (B5): no coroutine Mutex — the legacy
     * values are read outside any lock and the one decision (create installId, copy on a real upgrade) is taken under
     * the JVM lock, so concurrent first readers make one install and a caller inside a transaction can't deadlock.
     */
    suspend fun ready() {
        if (initialised) return
        if (synchronized(this) { load().getProperty(INSTALL_ID) != null }) {
            legacy.clear(fresh = false) // leftovers an Auto Backup restored: never trusted
            initialised = true
            return
        }
        val old = legacy.read()
        val upgrade = old.present && legacy.isPackageUpdate()
        val created = synchronized(this) {
            if (load().getProperty(INSTALL_ID) != null) return@synchronized false // another first reader won
            edit { p ->
                if (upgrade) {
                    old.adoptedFolder?.let { p[ADOPTED_FOLDER] = it }
                    old.lastPush?.let { p[PUSH_CURSOR] = it.toString() }
                    old.lastSnapshotPush?.let { p[SNAPSHOT_CURSOR] = it.toString() }
                    if (old.backupCounts.isNotEmpty()) p[BACKUP_COUNTS] = counts(old.backupCounts)
                    p[REAL_UPGRADE] = "1"
                }
                p[DEVICE_ID] = (if (upgrade) old.deviceId else null) ?: UUID.randomUUID().toString()
                p[INSTALL_ID] = UUID.randomUUID().toString()
            }
            true
        }
        legacy.clear(fresh = created && !upgrade)
        initialised = true
    }

    suspend fun installId(): String = get(INSTALL_ID)!!

    /** Backup envelope `deviceId`. */
    suspend fun deviceId(): String = get(DEVICE_ID)!!

    /** This install came from ≤ 1.3 by an in-place update and hasn't adopted a 1.3 file yet (G3 row 4). */
    suspend fun realUpgrade(): Boolean = get(REAL_UPGRADE) == "1"

    suspend fun isAdopted(repo: String): Boolean {
        ready()
        return adoptionFile(repo).exists()
    }

    suspend fun adopt(repo: String) {
        ready()
        dir.mkdirs()
        adoptionFile(repo).writeText("1")
        version.value++
    }

    /** BUG-177: this install owns no data repo any more — the next push asks Restore or Replace again (SM-D-05). */
    suspend fun unadoptAll() {
        ready()
        dir.listFiles { f -> f.name.startsWith(ADOPTED_PREFIX) }?.forEach { it.delete() }
        version.value++
    }

    /** The folder this install has written to (or restored from) — see FolderBackupWriter.preserveExisting. */
    suspend fun adoptedFolder(): String? = get(ADOPTED_FOLDER)

    suspend fun adoptedFromChecksum(): String? = get(ADOPTED_CHECKSUM)

    /**
     * Restore or adopt (G3): the folder file with [checksum] is ours now, and the one-time 1.3 adoption is used up.
     * [uri] null = only the checksum (a restore from elsewhere: the first write still keeps a kalil-previous copy).
     */
    suspend fun adoptFolder(uri: String?, checksum: String?) = set {
        uri?.let { u -> it[ADOPTED_FOLDER] = u }
        if (checksum != null) it[ADOPTED_CHECKSUM] = checksum else it.remove(ADOPTED_CHECKSUM)
        it.remove(REAL_UPGRADE)
    }

    suspend fun setAdoptedFolder(uri: String) = set { it[ADOPTED_FOLDER] = uri }

    /**
     * NEW-02 (T449): a restore from a file other than this app's own latest in [uri] — the next write into [uri] keeps
     * this app's file there as a kalil-previous copy first ([mustPreserve]), even though the folder is adopted.
     */
    suspend fun forcePreserve(uri: String) = set { it[FORCE_PRESERVE] = uri }

    suspend fun mustPreserve(uri: String): Boolean = get(FORCE_PRESERVE) == uri

    /** After a successful write into the folder: nothing more to keep. */
    suspend fun preserveDone() = set { it.remove(FORCE_PRESERVE) }

    /**
     * NEW-12: the folder file F already copied to kalil-previous, as "<uri>|<checksum(F)>" — a retry after a failed
     * first write never copies the same file again.
     */
    suspend fun preservedCopy(): String? = get(PRESERVED)

    suspend fun setPreservedCopy(key: String) = set { it[PRESERVED] = key }

    /**
     * NEW-03: counts the restores. A backup that read its snapshot before a restore compares it after the folder write
     * and never commits its success or counts over the restored data (like [pushEpoch] for a push).
     */
    suspend fun restoreEpoch(): Long = get(RESTORE_EPOCH)?.toLongOrNull() ?: 0L

    suspend fun bumpRestoreEpoch() = set {
        it[RESTORE_EPOCH] = ((it.getProperty(RESTORE_EPOCH)?.toLongOrNull() ?: 0L) + 1).toString()
    }

    /** "Keep separate" (G3): this install writes installId-suffixed files in [uri]. */
    suspend fun separateIn(uri: String): Boolean = get(SEPARATE_FOLDER) == uri

    suspend fun keepSeparate(uri: String) = set { it[SEPARATE_FOLDER] = uri }

    /** Push cursor: the DB write stamp up to which everything was pushed (B1; null = push everything). */
    suspend fun pushCursor(): Long? = get(PUSH_CURSOR)?.toLongOrNull()

    suspend fun snapshotCursor(): Long? = get(SNAPSHOT_CURSOR)?.toLongOrNull()

    /** 009 A-13: a GitHub restore happened on this install and the folder's module data wasn't offered yet. */
    suspend fun gitHubRestoredPending(): Boolean = get(GITHUB_RESTORED) == "1"

    suspend fun markGitHubRestored() = set { it[GITHUB_RESTORED] = "1" }

    suspend fun clearGitHubRestored() = set { it.remove(GITHUB_RESTORED) }

    /** 009 FR-RX61: a task reminder's „מחר“ — task id → epoch millis it rings again (device-local, like a snooze). */
    suspend fun medTaskSnoozes(): Map<String, Long> = get(MED_TASK_SNOOZES).orEmpty().split(',')
        .mapNotNull { p -> p.split('=').takeIf { it.size == 2 }?.let { (k, v) -> v.toLongOrNull()?.let { k to it } } }
        .toMap()

    suspend fun snoozeMedTask(id: String, until: Long?) {
        val next = medTaskSnoozes() - id + (if (until != null) mapOf(id to until) else emptyMap())
        set { p -> p[MED_TASK_SNOOZES] = next.entries.joinToString(",") { "${it.key}=${it.value}" } }
    }

    /** 009 FR-RX34: the care card's self-opening triggers already shown (device-local, never backed up). */
    suspend fun careCardShown(): Set<String> = get(CARE_CARD_SHOWN).orEmpty().split(',').filter { it.isNotBlank() }
        .toSet()

    suspend fun markCareCardShown(key: String) {
        val next = (careCardShown().toList() - key + key).takeLast(CARE_CARD_KEEP)
        set { p -> p[CARE_CARD_SHOWN] = next.joinToString(",") }
    }

    /** 016 T732 (plan §2.1): the one-time „הוסף חומר פעיל ומינון במ״ג“ row was dismissed on this install. */
    suspend fun levelHintHidden(): Boolean = get(LEVEL_HINT_HIDDEN) == "1"

    suspend fun hideLevelHint() = set { it[LEVEL_HINT_HIDDEN] = "1" }

    /** 016 T733 (A-2): the area's one-time „האזור התחדש“ line was seen (or the intro was seen in 1.9.7 itself). */
    suspend fun medAreaNewSeen(): Boolean = get(MED_AREA_NEW_SEEN) == "1"

    suspend fun markMedAreaNewSeen() = set { it[MED_AREA_NEW_SEEN] = "1" }

    /** „מחק את נתוני הליווי“ (FR-RX06): the triggers name symptoms and days, so they go too. */
    suspend fun clearCareCardShown() = set {
        it.remove(CARE_CARD_SHOWN)
        it.remove(LEVEL_HINT_HIDDEN)
        it.remove(LOW_INTAKE_REPEATED)
        it.remove(SUMMARY_WEEK4) // a beta-only key: the week-4 „once“ lives in med_settings now (D9-05)
    }

    /** 010 A-16: the one-shot photo-sharing default ([SettingsStore.pinPhotoDefault]) ran on this install. */
    suspend fun photoDefaultPinned(): Boolean = get(PHOTO_DEFAULT_PINNED) == "1"

    suspend fun markPhotoDefaultPinned() = set { it[PHOTO_DEFAULT_PINNED] = "1" }

    /** 011 A-23 / round 5 Q5: when a restore last emptied the change history (the sheet's info line); null = never. */
    suspend fun journalResetAt(): Long? = get(JOURNAL_RESET_AT)?.toLongOrNull()

    suspend fun markJournalReset(at: Long) = set { p -> p[JOURNAL_RESET_AT] = at.toString() }

    /**
     * 011 T613 (FR-H60, A-16): the „מה זז“ card. [whatMovedFrom] is when this install first asked (its data before that
     * moment is from before 1.9); [whatMovedNoneAt] remembers a "nothing to show" answer (so 30 days later, when the
     * journal of the first days is pruned, it isn't asked again — only a later restore re-opens the question).
     */
    suspend fun whatMovedFrom(now: Long): Long {
        get(WHAT_MOVED_FROM)?.toLongOrNull()?.let { return it }
        set { p -> p.putIfAbsent(WHAT_MOVED_FROM, now.toString()) }
        return get(WHAT_MOVED_FROM)?.toLongOrNull() ?: now
    }

    suspend fun whatMovedDone(): Boolean = get(WHAT_MOVED_DONE) == "1"

    suspend fun markWhatMovedDone() = set { p -> p[WHAT_MOVED_DONE] = "1" }

    suspend fun whatMovedNoneAt(): Long? = get(WHAT_MOVED_NONE_AT)?.toLongOrNull()

    suspend fun markWhatMovedNone(at: Long) = set { p -> p[WHAT_MOVED_NONE_AT] = at.toString() }

    /** 009 FR-RX24: the day the repeated low-intake line was last shown (at most once per 7 days). */
    suspend fun lowIntakeRepeatedOn(): String? = get(LOW_INTAKE_REPEATED)

    suspend fun markLowIntakeRepeated(day: String) = set { p -> p[LOW_INTAKE_REPEATED] = day }

    /** 012 FR-W02: Movement's „לחבר את השעון“ is hidden for good (✕, or the watch was connected). Device-only. */
    suspend fun watchLinkHidden(): Boolean = get(WATCH_LINK_HIDDEN) == "1"

    suspend fun hideWatchLink() = set { p -> p[WATCH_LINK_HIDDEN] = "1" }

    /**
     * 013 FR-C03 (A-5, A-32): the safety check was finished, or its one-time home card put away with ✕. Only this flag
     * is kept — never an answer (SC-C4). Device-only, so after a reinstall the card may show once more.
     */
    suspend fun safetyCheckDone(): Boolean = get(SAFETY_CHECK_DONE) == "1"

    suspend fun markSafetyCheckDone() = set { p -> p[SAFETY_CHECK_DONE] = "1" }

    /**
     * Counts the resets ([clearPushCursors]). A reset of a cursor that was already null leaves the cursor as it was,
     * so a push compares this too (BUG-020, F28 M1): a restore during the first push after "Use this phone's data".
     */
    suspend fun pushEpoch(): Long = get(PUSH_EPOCH)?.toLongOrNull() ?: 0L

    /**
     * G7 compare-and-set: moves the cursor only when nobody reset it since [expected] (and [epoch], when given) was
     * read — a restore during the upload clears it, and that must win. Returns false when it changed meanwhile.
     */
    suspend fun advancePushCursor(expected: Long?, to: Long, snapshot: Boolean, epoch: Long? = null): Boolean {
        ready()
        synchronized(this) {
            val p = load()
            if (p.getProperty(PUSH_CURSOR)?.toLongOrNull() != expected) return false
            if (epoch != null && (p.getProperty(PUSH_EPOCH)?.toLongOrNull() ?: 0L) != epoch) return false
            edit {
                it[PUSH_CURSOR] = to.toString()
                if (snapshot) it[SNAPSHOT_CURSOR] = to.toString()
            }
        }
        version.value++
        return true
    }

    /** After every restore and adopt (SM-D-07, G8): everything is pushed again. */
    suspend fun clearPushCursors() = set {
        it.remove(PUSH_CURSOR)
        it.remove(SNAPSHOT_CURSOR)
        it[PUSH_EPOCH] = ((it.getProperty(PUSH_EPOCH)?.toLongOrNull() ?: 0L) + 1).toString()
    }

    /** Live row counts at the last good folder backup (R05). */
    suspend fun lastBackupCounts(): Map<String, Int> = get(BACKUP_COUNTS).orEmpty().split(',').mapNotNull {
        it.split('=').takeIf { kv -> kv.size == 2 }?.let { kv -> kv[1].toIntOrNull()?.let { n -> kv[0] to n } }
    }.toMap()

    suspend fun setLastBackupCounts(counts: Map<String, Int>) = set { it[BACKUP_COUNTS] = counts(counts) }

    /**
     * 005 T470 (D-64, A-2): the experiment "send the photo straight to Claude" — OFF by default, on this install only
     * (never in PortableSettings, the settings DataStore or Auto Backup). R2-02: in [LOOP_FILE], not [FILE].
     */
    suspend fun handoffEnabled(): Boolean = loopGet(HANDOFF) == "1"

    /**
     * R1-03: switching it off also drops a pending "זה עבד?" — never asked about an experiment that is off. R2-05: the
     * "asked enough" marker stays, so OFF then ON never asks again.
     */
    suspend fun setHandoffEnabled(on: Boolean) = loopSet {
        if (on) {
            it[HANDOFF] = "1"
        } else {
            it.remove(HANDOFF)
            if (it.getProperty(HANDOFF_ASK) != ASK_DONE) it.remove(HANDOFF_ASK)
        }
    }

    /** 005 T472 (A-15): his answer to "זה עבד?" — null until he answered. */
    suspend fun handoffWorked(): Boolean? = loopGet(HANDOFF_WORKED)?.let { it == "1" }

    /** A photo was sent and "זה עבד?" hasn't been answered yet: asked at the next import, or else the next Snap. */
    suspend fun handoffAskPending(): Boolean = loopGet(HANDOFF_ASK).let { it == ASK_AFTER_SEND || it == ASK_AT_SNAP }

    /** R1-03: only the first ask after a send happens at an import; after "later" it waits for the next Snap. */
    suspend fun handoffAskAtImport(): Boolean = loopGet(HANDOFF_ASK) == ASK_AFTER_SEND

    /** After a send — unless he already put the question off twice (then it stays put off). */
    suspend fun setHandoffAskPending() = loopSet {
        if (it.getProperty(HANDOFF_ASK) == null) it[HANDOFF_ASK] = ASK_AFTER_SEND
    }

    /** R1-03: "later" asks at most once more, at the next Snap; a second "later" ends it. */
    suspend fun deferHandoffAsk() = loopSet {
        it[HANDOFF_ASK] = if (it.getProperty(HANDOFF_ASK) == ASK_AFTER_SEND) ASK_AT_SNAP else ASK_DONE
    }

    /** 005 T473 (A-2, A-10 rule 8): the Snap loop events, one serialized key (`SnapLoopStats.encode`). */
    suspend fun loopEvents(): String? = loopGet(LOOP_EVENTS)

    /** Read-modify-write under the loop file's lock: two events at once never lose one. */
    suspend fun updateLoopEvents(change: (String?) -> String) = loopSet {
        it[LOOP_EVENTS] = change(it.getProperty(LOOP_EVENTS))
    }

    suspend fun answerHandoffWorked(worked: Boolean) = loopSet {
        it[HANDOFF_WORKED] = if (worked) "1" else "0"
        it.remove(HANDOFF_ASK)
    }

    /**
     * R2-02: the loop's own file. Its first use moves any 1.4.2-beta loop/handoff keys out of [FILE] once (the loop
     * file is written first, so a crash in between keeps the values; a leftover in [FILE] is only removed).
     */
    private fun loopReady() {
        if (loopMoved) return
        synchronized(this) {
            synchronized(loopLock) {
                if (loopMoved) return
                val identity = load(FILE)
                val keys = LOOP_KEYS.filter { identity.getProperty(it) != null }
                if (keys.isNotEmpty()) {
                    if (!File(dir, LOOP_FILE).isFile) {
                        edit(LOOP_FILE) { p -> keys.forEach { p[it] = identity.getProperty(it) } }
                    }
                    edit(FILE) { p -> keys.forEach { p.remove(it) } }
                }
                loopMoved = true
            }
        }
    }

    /**
     * 006 A-10: the foods he said "אל תציע" to (library ids and bank ids) — device-only (noBackupFilesDir, its own file
     * and lock), so a reinstall forgets them (a documented known limit). Logging a food never clears it; only
     * "הצע שוב" or the Settings list does.
     */
    suspend fun dismissedFoods(): Set<String> {
        ready()
        return synchronized(suggestLock) { load(SUGGEST_FILE).getProperty(DISMISSED) }
            ?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
    }

    suspend fun setDismissed(id: String, dismissed: Boolean) {
        require(',' !in id)
        ready()
        synchronized(suggestLock) {
            edit(SUGGEST_FILE) { p ->
                val now = p.getProperty(DISMISSED)?.split(',')?.filter { it.isNotBlank() }.orEmpty()
                val next = if (dismissed) (now + id).distinct() else now - id
                if (next.isEmpty()) p.remove(DISMISSED) else p[DISMISSED] = next.joinToString(",")
            }
        }
        version.value++
    }

    private val suggestLock = Any()

    /**
     * 007 A-31: true only the first time Add food opens on this install (the "type calories in the search" hint); the
     * call marks it seen. Device-only, like the dismissals — a reinstall shows it once more (accepted).
     */
    suspend fun takeAddFoodHint(): Boolean {
        ready()
        val first = synchronized(suggestLock) {
            var unseen = false
            edit(SUGGEST_FILE) { p ->
                unseen = p.getProperty(ADD_FOOD_HINT) == null
                p[ADD_FOOD_HINT] = "1"
            }
            unseen
        }
        return first
    }

    /**
     * 008 FR-E50/E70 (A-13): the morning marks — the day the yesterday card / the lapse line were put away („לא עכשיו“)
     * and the day line C was last shown. Device-only, like the dismissals (a reinstall may show a line once more).
     */
    suspend fun morningMarks(): MorningMarks {
        ready()
        val p = synchronized(suggestLock) { load(SUGGEST_FILE) }
        return MorningMarks(p.getProperty(CARD_HIDDEN), p.getProperty(LAPSE_HIDDEN), p.getProperty(LAST_CALM))
    }

    /** „לא עכשיו“ on [day]'s morning: the card (and its line) or just the one-line lapse card. */
    suspend fun hideMorning(day: String, card: Boolean) = suggestSet {
        if (card) it[CARD_HIDDEN] = day
        it[LAPSE_HIDDEN] = day
    }

    /** A-13: line C was shown on [day] (at most once per 7 days). */
    suspend fun calmShown(day: String) = suggestSet { it[LAST_CALM] = day }

    /**
     * 012 FR-W34 (T627): the logical day the short-night line was put away (✕). Only the day — the night's minutes
     * are never written anywhere (FR-W33, SC-W3); they live in memory in `HealthConnectSleep`.
     */
    suspend fun sleepLineHiddenOn(): String? {
        ready()
        return synchronized(suggestLock) { load(SUGGEST_FILE).getProperty(SLEEP_LINE_HIDDEN) }
    }

    suspend fun hideSleepLine(day: String) = suggestSet { it[SLEEP_LINE_HIDDEN] = day }

    /** FR-W36: the sleep switch off forgets the dismissed day too. */
    suspend fun clearSleepLine() = suggestSet { it.remove(SLEEP_LINE_HIDDEN) }

    private suspend fun suggestSet(change: (Properties) -> Unit) {
        ready()
        synchronized(suggestLock) { edit(SUGGEST_FILE, change) }
        version.value++
    }

    private suspend fun loopGet(key: String): String? {
        ready() // the install's one-time init still runs first (and off Main, R1-04)
        loopReady()
        beforeLoopRead?.invoke()
        return synchronized(loopLock) { load(LOOP_FILE).getProperty(key) }
    }

    private suspend fun loopSet(change: (Properties) -> Unit) {
        ready()
        loopReady()
        synchronized(loopLock) { edit(LOOP_FILE, change) }
        version.value++
    }

    private suspend fun get(key: String): String? {
        ready()
        return synchronized(this) { load().getProperty(key) }
    }

    private suspend fun set(change: (Properties) -> Unit) {
        ready()
        synchronized(this) { edit(FILE, change) }
        version.value++
    }

    private fun load(name: String = FILE): Properties = Properties().apply {
        val f = File(dir, name)
        if (f.isFile) f.inputStream().use { load(it) }
    }

    /**
     * Atomic: tmp → fsync → rename, so a crash never leaves half a file. R2-02: the fsync makes the new bytes durable
     * before the rename — a power loss can't leave a zero-length file behind the new name.
     */
    private fun edit(name: String = FILE, change: (Properties) -> Unit) {
        val p = load(name)
        change(p)
        dir.mkdirs()
        val tmp = File(dir, "$name.tmp")
        FileOutputStream(tmp).use {
            p.store(it, null)
            it.fd.sync()
        }
        check(tmp.renameTo(File(dir, name))) { "Cannot save device-local state" }
        syncDir()
    }

    /**
     * R3-07: the rename itself is made durable too (the directory entry), so after a power loss the loop move's
     * order still holds — the loop file exists before the keys leave [FILE]. Best effort: not every file system
     * lets a directory be opened for sync, and the atomic rename is safe without it.
     */
    private fun syncDir() {
        runCatching {
            val read = java.nio.file.StandardOpenOption.READ
            java.nio.channels.FileChannel.open(dir.toPath(), read).use { it.force(true) }
        }
    }

    private fun counts(map: Map<String, Int>) = map.entries.joinToString(",") { (k, v) -> "$k=$v" }

    private fun adoptionFile(repo: String) =
        File(dir, ADOPTED_PREFIX + repo.lowercase().replace(Regex("[^a-z0-9._-]"), "_"))

    private companion object {
        const val ADOPTED_PREFIX = "sync-adopted-"
        const val FILE = "device-local.properties"

        /** R2-02: the Snap loop stats and the handoff keys (A-2: noBackupFilesDir too, never Auto Backup). */
        const val LOOP_FILE = "snap-loop.properties"

        /** 006 A-10: "usual now" dismissals (noBackupFilesDir, own lock). */
        const val SUGGEST_FILE = "suggestions.properties"
        const val DISMISSED = "dismissedFoods"
        const val ADD_FOOD_HINT = "addFoodKcalHintSeen"
        const val CARD_HIDDEN = "yesterdayCardHidden"
        const val LAPSE_HIDDEN = "lapseLineHidden"
        const val LAST_CALM = "lastCalmLine"
        const val SLEEP_LINE_HIDDEN = "sleepLineHidden"
        const val INSTALL_ID = "installId"
        const val PHOTO_DEFAULT_PINNED = "photoDefaultPinned"
        const val DEVICE_ID = "deviceId"
        const val REAL_UPGRADE = "realUpgrade"
        const val ADOPTED_FOLDER = "adoptedFolder"
        const val ADOPTED_CHECKSUM = "adoptedFromChecksum"
        const val SEPARATE_FOLDER = "separateFolder"
        const val PUSH_CURSOR = "pushCursor"
        const val SNAPSHOT_CURSOR = "snapshotCursor"
        const val GITHUB_RESTORED = "gitHubRestoredModuleOffer"
        const val MED_TASK_SNOOZES = "medTaskSnoozes"
        const val CARE_CARD_SHOWN = "careCardShown"
        const val LEVEL_HINT_HIDDEN = "medLevelHintHidden"
        const val MED_AREA_NEW_SEEN = "medAreaNewSeen"
        const val CARE_CARD_KEEP = 60
        const val LOW_INTAKE_REPEATED = "lowIntakeRepeated"
        const val WATCH_LINK_HIDDEN = "watchLinkHidden"
        const val SAFETY_CHECK_DONE = "safetyCheckDone"
        const val JOURNAL_RESET_AT = "journalResetAt"
        const val WHAT_MOVED_FROM = "whatMovedFrom"
        const val WHAT_MOVED_DONE = "whatMovedDone"
        const val WHAT_MOVED_NONE_AT = "whatMovedNoneAt"
        const val SUMMARY_WEEK4 = "summaryWeek4"
        const val PUSH_EPOCH = "pushEpoch"
        const val BACKUP_COUNTS = "lastBackupCounts"
        const val FORCE_PRESERVE = "forcePreserve"
        const val PRESERVED = "preservedCopy"
        const val RESTORE_EPOCH = "restoreEpoch"
        const val HANDOFF = "handoffEnabled"
        const val HANDOFF_WORKED = "handoffWorked"
        const val HANDOFF_ASK = "handoffAskPending"
        const val LOOP_EVENTS = "snapLoopEvents"
        const val ASK_AFTER_SEND = "1"
        const val ASK_AT_SNAP = "2"
        const val ASK_DONE = "0"
        val LOOP_KEYS = listOf(LOOP_EVENTS, HANDOFF, HANDOFF_WORKED, HANDOFF_ASK)
    }
}

/** 008: the morning's device-only marks (logical days, `yyyy-MM-dd`; null = never). */
data class MorningMarks(val cardHidden: String? = null, val lapseHidden: String? = null, val lastCalm: String? = null)
