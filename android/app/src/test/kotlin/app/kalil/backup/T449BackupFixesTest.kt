package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.BuildConfig
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * T449 re-review #1 (docs/reviews/2026-11-09_state-machines-rereview-1.md): the backup and restore defects NEW-01,
 * NEW-02, NEW-03, NEW-11 and NEW-12, each reproduced first. No data loss, ever (Constitution I).
 */
@RunWith(AndroidJUnit4::class)
class T449BackupFixesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val old = TestDb()
    private val phone = TestDb()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After fun close() {
        old.close()
        phone.close()
    }

    private fun TestScope.settings(): SettingsStore = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.newFolder(), "s.preferences_pb") },
    )

    private fun service(
        settings: SettingsStore,
        factory: BackupFolderFactory = BackupFolderFactory { error("no folder") },
        mutex: DataMutex = DataMutex(),
    ) = BackupService(ctx, phone.db, liveClock, phone.dayClock, settings, testLocal(), mutex, factory)

    /** Follows phone.advance() (BackupService stamps kalil-previous names with it). */
    private val liveClock = object : java.time.Clock() {
        override fun getZone() = phone.clock.zone

        override fun withZone(zone: java.time.ZoneId?) = phone.clock.withZone(zone)

        override fun instant() = phone.clock.instant()
    }

    /** Waits up to [ms] of real time for [file], letting the test's own coroutines run meanwhile. */
    private suspend fun awaitFile(file: File, ms: Long = 5_000): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (file.exists()) return true
            delay(1)
            Thread.sleep(2)
        }
        return file.exists()
    }

    /** A real-time pause: the lock waits and file work run on real threads (the test's own clock is virtual). */
    private suspend fun pause() = kotlinx.coroutines.withContext(Dispatchers.Default) { delay(WAIT_MS) }

    private fun restoreOf(backup: BackupService, settings: SettingsStore, factory: BackupFolderFactory) =
        RestoreService(phone.db, backup, settings, factory, phone.clock)

    /** The owner's data on another phone, as a backup file. */
    private suspend fun oldBackup(): ParsedBackup {
        BackupSeed.seed(old.db)
        val s = BackupSerializer(old.db, old.clock, "1.4.0", "old")
        return s.parse(s.export())
    }

    private fun pendingJob() = File(ctx.filesDir, "${RestoreService.PENDING_DIR}/job.properties")

    /** A Replace restore that waits for the data lock and is then cut short (the process dies). */
    private suspend fun TestScope.abandonedReplace(
        backup: BackupService,
        restore: RestoreService,
        parsed: ParsedBackup,
    ) {
        val held = CompletableDeferred<Unit>()
        val holder = launch { backup.dataMutex.withLock("push") { held.await() } }
        while (!backup.dataMutex.isLocked) delay(1)
        val cut = async { restore.restore(parsed, RestoreMode.REPLACE) }
        while (!pendingJob().exists()) delay(1)
        delay(WAIT_MS)
        cut.cancel()
        held.complete(Unit)
        holder.join()
    }

    private suspend fun logToast() = FoodRepository(phone.db, phone.dayClock).log(
        FoodSource.MANUAL,
        listOf(NewItem("Toast", 50.0, 150.0, 5.0, 20.0, 3.0, ItemOrigin.MANUAL)),
    )

    private suspend fun liveNames() =
        phone.db.foodItemDao().all().filter { it.deletedAt == null }.map { it.name }

    // ---- NEW-01 (S1) ----------------------------------------------------------------------------------------------

    @Test
    fun `NEW-01 an abandoned Replace restore never wipes meals logged since`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        abandonedReplace(backup, restore, parsed)
        logToast() // the owner keeps using the phone; the restore never finished

        // Next cold start: the DB changed since the job was saved → never applied by itself.
        assertThat(restore.resumePending()).isNull()
        assertThat(liveNames()).contains("Toast")
        assertThat(phone.db.profileDao().get()).isNull() // nothing of the backup was applied
        // His current data was kept first, and the job waits for his answer (B20 banner).
        val safety = restore.safetyCopies().single()
        val kept = restore.parseSafetyCopy(safety.name)!!
        assertThat(kept.data.foodItems.map { it.name }).contains("Toast")
        assertThat(RestoreService.held.value).isTrue()
        assertThat(restore.resumePending()).isNull() // every start asks again, never re-copies or applies
        assertThat(restore.safetyCopies()).hasSize(1)

        // "Keep my current data": the job is gone, the meal stays.
        restore.discardHeld()
        assertThat(RestoreService.held.value).isFalse()
        assertThat(pendingJob().exists()).isFalse()
        assertThat(restore.resumePending()).isNull()
        assertThat(liveNames()).contains("Toast")
    }

    @Test
    fun `NEW-01 the owner can still finish a held Replace - a fresh safety copy first`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        abandonedReplace(backup, restore, parsed)
        logToast()
        restore.resumePending()
        assertThat(RestoreService.held.value).isTrue()

        assertThat(restore.finishHeld()).isNotNull()
        assertThat(phone.db.profileDao().get()).isNotNull() // the backup is in
        assertThat(liveNames()).doesNotContain("Toast")
        assertThat(restore.safetyCopies()).hasSize(2) // the copy at the hold + one right before applying
        assertThat(RestoreService.held.value).isFalse()
        assertThat(pendingJob().exists()).isFalse()
    }

    @Test
    fun `NEW-01 a resumed Replace over unchanged data still keeps a safety copy first`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        logToast() // data on this phone before the restore
        abandonedReplace(backup, restore, parsed) // cut short before it ever held the lock
        assertThat(restore.safetyCopies()).isEmpty()

        assertThat(restore.resumePending()).isNotNull() // nothing changed since: it resumes
        assertThat(phone.db.profileDao().get()).isNotNull()
        val kept = restore.parseSafetyCopy(restore.safetyCopies().single().name)!!
        assertThat(kept.data.foodItems.map { it.name }).contains("Toast")
    }

    @Test
    fun `NEW-01 a failure reported to the owner drops the pending job`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings, mutex = DataMutex(timeoutMs = 200))
        val restore = restoreOf(backup, settings) { error("no folder") }
        val held = CompletableDeferred<Unit>()
        val holder = launch { backup.dataMutex.withLock("push") { held.await() } }
        while (!backup.dataMutex.isLocked) delay(1)
        val failed = runCatching { restore.restore(parsed, RestoreMode.REPLACE) }
        assertThat(failed.exceptionOrNull()).isInstanceOf(DataMutexTimeout::class.java) // the screen says "failed"
        held.complete(Unit)
        holder.join()
        assertThat(pendingJob().exists()).isFalse()
        assertThat(restore.resumePending()).isNull() // never applied later behind his back
        assertThat(phone.db.profileDao().get()).isNull()
    }

    // ---- NEW-02 (S1) ----------------------------------------------------------------------------------------------

    @Test
    fun `NEW-02 restoring another app's file keeps this app's own folder file as kalil-previous`() = runTest {
        val root = tmp.newFolder("Kalil")
        // This app's own file, written by an earlier install of this app (the owner's history A).
        BackupSeed.seed(old.db)
        val mine = BackupSerializer(old.db, old.clock, "1.4.0", "old", appId = BuildConfig.APPLICATION_ID)
            .let { it.export() }
        File(root, OWN_LATEST).writeText(mine)
        // Another app's (alpha's) newer file B — the one he picks.
        val other = TestDb(java.time.Instant.parse("2026-11-08T06:00:00Z"))
        app.kalil.qa.Personas.seed(other.db, app.kalil.qa.Personas.Persona.STEADY_30)
        File(root, "kalil-app.kalil.other-latest.json")
            .writeText(BackupSerializer(other.db, other.clock, "1.4.0", "alpha", appId = "app.kalil.other").export())
        other.close()

        val settings = settings()
        val backup = service(settings, { FileBackupFolder(root) })
        val restore = restoreOf(backup, settings) { FileBackupFolder(root) }
        val found = restore.scanFolder("content://kalil", pick = "kalil-app.kalil.other-latest.json")
            as ScanResult.Found
        assertThat(found.backup.meta.appId).isEqualTo("app.kalil.other")
        restore.restore(found.backup, RestoreMode.REPLACE, fromFolderUri = "content://kalil")

        // This app's file was not what he restored: it is not adopted, so G3 asks before anything overwrites it …
        assertThat(backup.backUpToFolder(ownerConfirmed = true))
            .isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA))
        assertThat(File(root, OWN_LATEST).readText()).isEqualTo(mine)
        // … and "Replace with this phone" keeps it as a kalil-previous copy first.
        assertThat(backup.replaceFolderWithThisPhone()).isInstanceOf(BackupOutcome.Written::class.java)
        val previous = root.list()!!.filter { it.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) }
        assertThat(previous.map { File(root, it).readText() }).contains(mine)
    }

    @Test
    fun `NEW-02 restoring a daily file keeps this install's own latest as kalil-previous before the first write`() =
        runTest {
            val root = tmp.newFolder("Kalil")
            val settings = settings()
            val backup = service(settings, { FileBackupFolder(root) })
            settings.setBackupFolder("content://kalil")
            BackupSeed.seed(phone.db)
            assertThat(backup.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java) // this phone's own file
            val mine = File(root, OWN_LATEST).readText()
            // He restores an older daily copy (no latest is picked: he imports it as a file).
            val daily = BackupSerializer(old.db, old.clock, "1.4.0", "old").run { parse(export()) }
            val restore = restoreOf(backup, settings) { FileBackupFolder(root) }
            restore.restore(daily, RestoreMode.REPLACE)

            assertThat(backup.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
            val previous = root.list()!!.filter { it.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) }
            assertThat(previous.map { File(root, it).readText() }).contains(mine)
        }

    @Test
    fun `NEW-02 guard - restoring this app's own latest file adopts it, no extra copy`() = runTest {
        val root = tmp.newFolder("Kalil")
        BackupSeed.seed(old.db)
        File(root, OWN_LATEST)
            .writeText(BackupSerializer(old.db, old.clock, "1.4.0", "old", appId = BuildConfig.APPLICATION_ID).export())
        val settings = settings()
        val backup = service(settings, { FileBackupFolder(root) })
        val restore = restoreOf(backup, settings) { FileBackupFolder(root) }
        val found = restore.scanFolder("content://kalil") as ScanResult.Found
        restore.restore(found.backup, RestoreMode.REPLACE, fromFolderUri = "content://kalil")
        assertThat(backup.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(root.list()!!.filter { it.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) }).isEmpty()
    }

    // ---- NEW-03 (S2) ----------------------------------------------------------------------------------------------

    /** The folder write of this app's latest file waits for [gate] once — a slow provider (SAF). */
    private class GatedFolder(root: File, val started: CompletableDeferred<Unit>, val gate: CompletableDeferred<Unit>) :
        BackupFolder by FileBackupFolder(root) {
        private val inner = FileBackupFolder(root)
        private var first = true

        override fun write(path: String, bytes: ByteArray) {
            if (first && path.endsWith("-latest.json.tmp")) {
                first = false
                started.complete(Unit)
                runBlocking { gate.await() }
            }
            inner.write(path, bytes)
        }
    }

    @Test
    fun `NEW-03 a backup that read its snapshot before a restore never commits after it`() = runTest {
        BackupSeed.seed(phone.db) // 1 meal, 1 weigh-in…
        val root = tmp.newFolder("Kalil")
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val folder = GatedFolder(root, started, gate)
        val settings = settings()
        settings.setBackupFolder("content://kalil")
        val backup = service(settings, { folder })
        val restore = restoreOf(backup, settings) { folder }
        val running = async(Dispatchers.Default) { backup.backUpToFolder() }
        started.await() // its snapshot is read and the lock released; the folder write is slow

        val empty = BackupSerializer(old.db, old.clock, "1.4.0", "old").run { parse(export()) }
        restore.restore(empty, RestoreMode.REPLACE) // the owner restores meanwhile
        val baseline = backup.liveCounts()
        gate.complete(Unit)
        assertThat(running.await()).isInstanceOf(BackupOutcome.Written::class.java)

        // The restore's baseline stands and the folder holds the restored data, not the snapshot from before.
        assertThat(backup.local.lastBackupCounts()).isEqualTo(baseline)
        val written = backup.serializer().parse(File(root, OWN_LATEST).readText())
        assertThat(written.data.weightEntries).isEmpty()
    }

    // ---- NEW-11 (S3) ----------------------------------------------------------------------------------------------

    @Test
    fun `NEW-11 a startup resume never deletes a newer restore's pending copy`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        abandonedReplace(backup, restore, parsed) // job A, left from the last run
        val holdA = CompletableDeferred<Unit>()
        val holder = launch { backup.dataMutex.withLock("backup") { holdA.await() } }
        while (!backup.dataMutex.isLocked) delay(1)
        val resume = async { restore.resumePending() } // app start: A waits for the lock
        pause()
        val newer = async { restore.restore(parsed, RestoreMode.MERGE) } // B: the owner restores at once
        pause()
        val holdB = CompletableDeferred<Unit>()
        val second = launch { backup.dataMutex.withLock("push") { holdB.await() } } // queued after A
        pause()
        holdA.complete(Unit)
        holder.join()
        resume.await() // A finished and cleared its own job …
        assertThat(awaitFile(pendingJob())).isTrue() // … B's copy is there while B waits
        assertThat(pendingJob().readText()).contains("mode=MERGE")
        holdB.complete(Unit)
        second.join()
        newer.await()
        assertThat(pendingJob().exists()).isFalse()
    }

    // ---- NEW-12 (S3) ----------------------------------------------------------------------------------------------

    @Test
    fun `NEW-12 kalil-previous names carry the appId and each app prunes only its own`() {
        val root = tmp.newFolder("Shared")
        val folder = FileBackupFolder(root)
        val serializer = BackupSerializer(phone.db, phone.clock, "1.4.0", "d")
        val inspect = FolderBackupWriter.inspector(serializer)
        val beta = FolderBackupWriter(folder, inspect, FolderBackupWriter.baseFor("app.kalil.beta"))
        val alpha = FolderBackupWriter(folder, inspect, FolderBackupWriter.baseFor("app.kalil.dev"))
        val json = runBlocking { serializer.export() }
        (1..12).forEach { File(root, "kalil-previous-20261101-0000%02d.json".format(it)).writeText(json) } // ≤ 1.3
        beta.write(json, "2026-11-07")
        alpha.write(json, "2026-11-07")
        (1..12).forEach { beta.preserveExisting("20261107-1000%02d".format(it)) }
        alpha.preserveExisting("20261107-090000")

        val names = root.list()!!.filter { it.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) }
        val betas = names.filter { it.startsWith("kalil-previous-app.kalil.beta-") }.sorted()
        assertThat(betas).hasSize(FolderBackupWriter.KEEP_PREVIOUS)
        assertThat(betas.first()).isEqualTo("kalil-previous-app.kalil.beta-20261107-100003.json")
        assertThat(names).contains("kalil-previous-app.kalil.dev-20261107-090000.json") // alpha's survives
        val legacy = names.filter { Regex("""kalil-previous-\d{8}-\d{6}\.json""").matches(it) }.sorted()
        assertThat(legacy).hasSize(FolderBackupWriter.KEEP_PREVIOUS) // pruned only among themselves
        assertThat(legacy.first()).isEqualTo("kalil-previous-20261101-000003.json")
    }

    /** Its first write of this app's latest file fails (a flaky provider), then it works. */
    private class FlakyFolder(root: File) : BackupFolder by FileBackupFolder(root) {
        private val inner = FileBackupFolder(root)
        var failNext = true

        override fun write(path: String, bytes: ByteArray) {
            if (failNext && path.endsWith("-latest.json.tmp")) {
                failNext = false
                throw java.io.IOException("provider hiccup")
            }
            inner.write(path, bytes)
        }
    }

    @Test
    fun `NEW-12 a failed first write never makes a second kalil-previous copy of the same file`() = runTest {
        val root = tmp.newFolder("Kalil")
        val settings = settings()
        val folder = FlakyFolder(root)
        val backup = service(settings, { folder })
        settings.setBackupFolder("content://kalil")
        BackupSeed.seed(old.db) // this install's own file, from before the folder was adopted
        val own = BackupSerializer(
            old.db,
            old.clock,
            "1.4.0",
            "d",
            appId = BuildConfig.APPLICATION_ID,
            installId = backup.local.installId(),
        ).export()
        File(root, OWN_LATEST).writeText(own)

        assertThat(backup.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_UNAVAILABLE))
        phone.advance(5_000) // a retry, seconds later
        assertThat(backup.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        val previous = root.list()!!.filter { it.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) }
        assertThat(previous).hasSize(1)
        assertThat(File(root, previous.single()).readText()).isEqualTo(own)
    }

    private companion object {
        const val WAIT_MS = 300L
        val OWN_LATEST = FolderBackupWriter.baseFor(BuildConfig.APPLICATION_ID) + "-latest.json"
    }
}
