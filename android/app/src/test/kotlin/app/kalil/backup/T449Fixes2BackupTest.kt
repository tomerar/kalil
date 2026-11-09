package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.BuildConfig
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.repo.FastBreakThreshold
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.habits.HabitsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * T449 re-review #2 (docs/reviews/2026-11-09_state-machines-rereview-2.md): the backup and restore defects R2-02,
 * R2-03, R2-04, R2-05, R2-07 and R2-09, each reproduced first. No data loss, ever (Constitution I).
 */
@RunWith(AndroidJUnit4::class)
class T449Fixes2BackupTest {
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

    private fun service(settings: SettingsStore, factory: BackupFolderFactory = BackupFolderFactory { error("none") }) =
        BackupService(ctx, phone.db, liveClock, phone.dayClock, settings, testLocal(), DataMutex(), factory)

    /** Follows phone.advance() and phone.moveTo() (BackupService stamps kalil-previous names with it). */
    private val liveClock = object : java.time.Clock() {
        override fun getZone() = phone.clock.zone

        override fun withZone(zone: ZoneId?) = phone.clock.withZone(zone)

        override fun instant() = phone.clock.instant()
    }

    /** A real-time pause: the lock waits and file work run on real threads (the test's own clock is virtual). */
    private suspend fun pause() = withContext(Dispatchers.Default) { delay(WAIT_MS) }

    private fun restoreOf(backup: BackupService, settings: SettingsStore, factory: BackupFolderFactory) =
        RestoreService(phone.db, backup, settings, factory, phone.clock)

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

    private suspend fun log(name: String) = FoodRepository(phone.db, phone.dayClock).log(
        FoodSource.MANUAL,
        listOf(NewItem(name, 50.0, 150.0, 5.0, 20.0, 3.0, ItemOrigin.MANUAL)),
    )

    private suspend fun liveNames() =
        phone.db.foodItemDao().all().filter { it.deletedAt == null }.map { it.name }

    /** [name] is still on the phone, or in a safety copy kept before the Replace — never in neither. */
    private suspend fun kept(restore: RestoreService, name: String): Boolean = name in liveNames() ||
        restore.safetyCopies().any { c -> restore.parseSafetyCopy(c.name)!!.data.foodItems.any { it.name == name } }

    // ---- R2-02 (S1) -----------------------------------------------------------------------------------------------

    @Test
    fun `R2-02 a write at app start is never wiped by a resumed Replace`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        log("Toast")
        abandonedReplace(backup, restore, parsed)
        // The last run had kept its safety copy already, then was cut before the Replace (job.safety = 1).
        pendingJob().appendText("safety=1\n")

        val busy = CompletableDeferred<Unit>()
        val holder = launch { backup.dataMutex.withLock("backup") { busy.await() } }
        while (!backup.dataMutex.isLocked) delay(1)
        val resume = async { restore.resumePending() } // cold start: nothing changed yet → it waits for the lock
        pause()
        log("Bread") // another startup writer (a sync, a Health Connect import) lands meanwhile
        busy.complete(Unit)
        holder.join()
        resume.await()

        assertThat(kept(restore, "Bread")).isTrue()
    }

    @Test
    fun `R2-02 the safety copy and the Replace are one transaction - a write between them is never lost`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        log("Toast")
        val writer = CoroutineScope(Dispatchers.Default)
        var bread: kotlinx.coroutines.Deferred<Any>? = null
        restore.beforeReplace = {
            restore.beforeReplace = null
            val w = writer.async { log("Bread") }.also { bread = it }
            withContext(Dispatchers.Default) { withTimeoutOrNull(WRITE_WAIT_MS) { w.await() } }
        }
        restore.restore(parsed, RestoreMode.REPLACE) // the owner's Replace from Settings
        bread!!.await()

        assertThat(kept(restore, "Toast")).isTrue()
        assertThat(kept(restore, "Bread")).isTrue()
    }

    // ---- R2-03 (S3) -----------------------------------------------------------------------------------------------

    @Test
    fun `R2-03 a Replace killed after its commit is finished at the next start - never held`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        log("Toast")
        val outer = CompletableDeferred<kotlinx.coroutines.Job>()
        restore.afterReplace = {
            restore.afterReplace = null
            // The process dies right after the commit (R3-07: a plain cancel no longer stops the steps after it).
            outer.await().cancel()
            throw kotlinx.coroutines.CancellationException("process died")
        }
        val cut = async { restore.restore(parsed, RestoreMode.REPLACE) }
        outer.complete(cut)
        runCatching { cut.await() }
        assertThat(pendingJob().exists()).isTrue()

        restore.resumePending() // next cold start
        assertThat(RestoreService.held.value).isFalse() // the data is in: nothing to ask
        assertThat(pendingJob().exists()).isFalse()
        assertThat(settings.current().onboardingDone).isTrue() // the after-restore steps ran
        assertThat(backup.local.lastBackupCounts()).isEqualTo(backup.liveCounts())
    }

    // ---- R2-04 (S3) -----------------------------------------------------------------------------------------------

    @Test
    fun `R2-04 a failed Finish the restore clears the banner - a second tap reports nothing done`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings) { error("no folder") }
        abandonedReplace(backup, restore, parsed)
        log("Toast")
        restore.resumePending()
        assertThat(RestoreService.held.value).isTrue()

        restore.beforeReplace = { error("disk full") }
        assertThat(runCatching { restore.finishHeld() }.isFailure).isTrue() // the screen says it failed
        restore.beforeReplace = null
        assertThat(RestoreService.held.value).isFalse() // the job is gone: no banner offering it again
        assertThat(restore.finishHeld()).isNull() // a second tap does nothing (and the screen shows no success)
        assertThat(liveNames()).contains("Toast")
    }

    // ---- R2-05 (S3) -----------------------------------------------------------------------------------------------

    @Test
    fun `R2-05 a 1_4 backup restored after the re-encoding is never taken for 1_3 - a moved meal reopens its fast`() =
        runTest {
            val settings = settings()
            val habits = HabitsRepository(phone.db, phone.dayClock)
            BackupSeed.seed(phone.db)
            phone.db.fastLogDao().clear()
            habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
            habits.markLegacyFastsOnce(settings) // this 1.4 install's one-time re-encoding (its cut-off is now)
            phone.db.fastLogDao().clear()

            // His other 1.4 phone, 2 h ago: the fast broken by a meal at 12:00 that he later moved away (NEW-04).
            val now = phone.clock.millis()
            val minute = 60_000L
            old.db.fastLogDao().upsert(
                FastLogEntity(
                    "moved",
                    now - 15 * 60 * minute,
                    now - 120 * minute,
                    null,
                    now - 15 * 60 * minute,
                    now + 60 * minute,
                    now - 60 * minute,
                    FastStatus.BROKEN_EARLY,
                ),
            )
            val v14 = BackupSerializer(old.db, old.clock, "1.4.0", "old").run { parse(export()) }
            assertThat(v14.meta.formatVersion).isAtLeast(2)
            val backup = service(settings)
            restoreOf(backup, settings) { error("no folder") }.restore(v14, RestoreMode.MERGE)

            FoodRepository(phone.db, phone.dayClock, fastBreak = FastBreakThreshold(settings)).log(
                FoodSource.MANUAL,
                listOf(NewItem("Tea", 100.0, 0.0, 0.0, 0.0, 0.0, ItemOrigin.MANUAL)),
            )
            val row = phone.db.fastLogDao().all().single { it.id == "moved" }
            assertThat(row.status).isEqualTo(FastStatus.ACTIVE)
        }

    // ---- R2-07 (S3) -----------------------------------------------------------------------------------------------

    /** Records each write of this app's latest file; the first one after [armed] waits for [gate] (a slow SAF). */
    private class GatedFolder(root: File) : BackupFolder by FileBackupFolder(root) {
        private val inner = FileBackupFolder(root)
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val written = mutableListOf<String>()

        @Volatile var armed = false

        override fun write(path: String, bytes: ByteArray) {
            if (path.endsWith("-latest.json.tmp")) {
                written += String(bytes)
                if (armed) {
                    armed = false
                    started.complete(Unit)
                    runBlocking { gate.await() }
                }
            }
            inner.write(path, bytes)
        }
    }

    @Test
    fun `R2-07 a backup never clears a newer restore's keep-a-copy flag`() = runTest {
        val root = tmp.newFolder("Kalil")
        val folder = GatedFolder(root)
        val settings = settings()
        settings.setBackupFolder("content://kalil")
        val backup = service(settings) { folder }
        val restore = restoreOf(backup, settings) { folder }
        BackupSeed.seed(phone.db)
        assertThat(backup.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        val daily = BackupSerializer(old.db, old.clock, "1.4.0", "old").run { parse(export()) }
        restore.restore(daily, RestoreMode.REPLACE) // a daily file: the next write keeps this app's file first

        val f = root.listFiles()!!.single { it.name.endsWith("-latest.json") }.readText() // F, before the run
        folder.armed = true
        val running = async(Dispatchers.Default) { backup.backUpToFolder() }
        folder.started.await() // the first attempt is writing its (pre-restore) snapshot …
        val stale = folder.written.last()
        BackupSeed.seed(old.db)
        val other = BackupSerializer(old.db, old.clock, "1.4.0", "old").run { parse(export()) }
        restore.restore(other, RestoreMode.REPLACE) // … when he restores another daily file
        folder.gate.complete(Unit)
        assertThat(running.await()).isInstanceOf(BackupOutcome.Written::class.java)

        // The file the stale attempt left was kept as a kalil-previous copy before the restored data replaced it.
        val previous = root.list()!!.filter { it.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) }
        assertThat(previous.map { File(root, it).readText() }).contains(stale)
        // R3-01: the retry's copy (same second) never overwrites the first attempt's copy of F.
        assertThat(previous.map { File(root, it).readText() }).contains(f)
    }

    // ---- R2-09 (S4) -----------------------------------------------------------------------------------------------

    @Test
    fun `R2-09 kalil-previous copies made an hour apart in the DST fall-back hour never collide`() = runTest {
        val jerusalem = ZoneId.of("Asia/Jerusalem")
        phone.moveTo(jerusalem)
        // 01:30 on 25 Oct 2026, the first time (summer time); 01:30 comes again an hour later.
        val first = LocalDateTime.of(2026, 10, 25, 1, 30).atZone(jerusalem).withEarlierOffsetAtOverlap()
        phone.advance(first.toInstant().toEpochMilli() - phone.clock.millis())
        val root = tmp.newFolder("Kalil")
        BackupSeed.seed(old.db)
        val f0 = BackupSerializer(old.db, old.clock, "1.4.0", "old", appId = BuildConfig.APPLICATION_ID).export()
        File(root, OWN_LATEST).writeText(f0)
        val settings = settings()
        settings.setBackupFolder("content://kalil")
        val backup = service(settings) { FileBackupFolder(root) }
        BackupSeed.seed(phone.db)

        assertThat(backup.replaceFolderWithThisPhone()).isInstanceOf(BackupOutcome.Written::class.java)
        val f1 = File(root, OWN_LATEST).readText()
        phone.advance(Instant.ofEpochSecond(3_600).toEpochMilli()) // 01:30 again, winter time
        log("Toast")
        assertThat(backup.replaceFolderWithThisPhone()).isInstanceOf(BackupOutcome.Written::class.java)

        val previous = root.list()!!.filter { it.startsWith(FolderBackupWriter.PREVIOUS_PREFIX) }
        assertThat(previous.map { File(root, it).readText() }).containsAtLeast(f0, f1)
    }

    private companion object {
        const val WAIT_MS = 300L
        const val WRITE_WAIT_MS = 1_000L
        val OWN_LATEST = FolderBackupWriter.baseFor(BuildConfig.APPLICATION_ID) + "-latest.json"
    }
}
