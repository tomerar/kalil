package app.kalil.data.corrupt

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupErrorCode
import app.kalil.backup.BackupOutcome
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.backup.FileBackupFolder
import app.kalil.backup.RestoreService
import app.kalil.core.onboarding.OnboardingStep
import app.kalil.data.DatabaseVersionGuard
import app.kalil.data.KalilDatabase
import app.kalil.data.KalilDatabaseFactory
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.Random

/**
 * 012 T631 (FR-W70, FR-W71, SC-W4, A-2, A-5, A-23; F70 G1, R1): the owner's definition of done — a real SQLite file,
 * written by Kalil and then garbled (junk over its header and inside a page), is never deleted and is restorable:
 * it is moved byte-identical to `files/corrupt/<stamp>/`, the marker is set, nothing writes a backup, the latest
 * backup restores and clears the marker, and the damaged copy is still there afterwards.
 */
@RunWith(AndroidJUnit4::class)
class F70CorruptDatabaseTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val opened = mutableListOf<KalilDatabase>()
    private val phones = mutableListOf<TestDb>()
    private val clock = Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), ZoneId.of("Asia/Bangkok"))

    @Before
    @After
    fun clean() {
        opened.forEach { runCatching { it.close() } }
        opened.clear()
        phones.forEach { it.close() }
        phones.clear()
        ctx.deleteDatabase(KalilDatabase.NAME)
        File(ctx.filesDir, CorruptionState.DIR).deleteRecursively()
        CorruptionState.resetForTest()
        app.kalil.clearFileProviderCache() // the share test caches this test's roots (FileProviderCache.kt)
    }

    @After fun stop() = scope.cancel()

    private fun settings(name: String) =
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "$name.preferences_pb") })

    private fun dayClock(db: KalilDatabase) = DayClock(clock, db.profileDao()) { clock.zone }

    private fun service(db: KalilDatabase, settings: SettingsStore, local: DeviceLocalStore, folder: File) =
        BackupService(ctx, db, clock, dayClock(db), settings, local) { FileBackupFolder(folder) }

    /** The folder holds a backup of the seeded data, made before the damage (exportedAt 2026-11-07). */
    private suspend fun folderWithBackup(): File {
        val folder = tmp.newFolder("Kalil")
        val old = TestDb()
        try {
            BackupSeed.seed(old.db)
            val s = settings("old").apply { setBackupFolder(URI) }
            assertThat(service(old.db, s, testLocal(), folder).backUpToFolder()).isInstanceOf(
                BackupOutcome.Written::class.java,
            )
        } finally {
            old.close()
        }
        return folder
    }

    /** A real `kalil.db` with the seed in it, closed, then junk written over its header and inside its 2nd page. */
    private suspend fun garbledFixture(): ByteArray {
        val db = KalilDatabaseFactory.create(ctx)
        BackupSeed.seed(db)
        db.close()
        val file = ctx.getDatabasePath(KalilDatabase.NAME)
        CorruptMover.SIDE_FILES.forEach { File(file.path + it).delete() } // the close checkpointed the WAL
        val bytes = file.readBytes()
        val random = Random(GARBLE_SEED)
        ByteArray(HEADER).also(random::nextBytes).copyInto(bytes, 0)
        ByteArray(HEADER * 5).also(random::nextBytes).copyInto(bytes, PAGE + HEADER)
        file.writeBytes(bytes)
        return bytes
    }

    private fun open(): KalilDatabase = KalilDatabaseFactory.create(ctx).also { opened += it }

    private fun folderBytes(folder: File): Map<String, List<Byte>> =
        folder.walkTopDown().filter { it.isFile }.associate {
            it.relativeTo(folder).invariantSeparatorsPath to
                it.readBytes().toList()
        }

    @Test
    fun `F70_G1 SC-W4 a garbled database is kept byte-identical, nothing writes, the latest backup restores it`() =
        runBlocking {
            val folder = folderWithBackup()
            val fixture = garbledFixture()
            assertThat(DatabaseVersionGuard.isDamaged(ctx)).isTrue() // the start check sees it (A-2)

            // Room's own open finds the damage: the framework would delete the file; Kalil's callback moves it.
            val db = open()
            val profile = withContext(Dispatchers.IO) { db.profileDao().get() }
            assertThat(profile).isNull() // the open continued on a fresh file

            val copy = File(CorruptionState.newestCopy(ctx.filesDir), KalilDatabase.NAME)
            assertThat(copy.readBytes()).isEqualTo(fixture)
            assertThat(CorruptionState.marker(ctx.filesDir).isFile).isTrue()
            assertThat(CorruptionState.marked(ctx.filesDir)).isTrue()
            assertThat(CorruptionState.blocked()).isTrue()

            // Nothing writes: not even "Back up now" over the folder's good backup (A-2 d).
            val s = settings("new").apply { setBackupFolder(URI) }
            val local = testLocal()
            val backup = service(db, s, local, folder)
            val before = folderBytes(folder)
            assertThat(backup.backUpToFolder(ownerConfirmed = true))
                .isEqualTo(BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED))
            assertThat(backup.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED))
            assertThat(folderBytes(folder)).isEqualTo(before)

            // „שחזר מהגיבוי האחרון“: the existing restore path, the backup from before the damage.
            val recovery =
                CorruptRecovery(ctx, s, RestoreService(db, backup, s, { FileBackupFolder(folder) }, clock), local)
            val latest = recovery.latest()!!
            assertThat(latest.choice.key).endsWith("-latest.json")
            assertThat(recovery.restore(latest)).isTrue()

            assertThat(withContext(Dispatchers.IO) { db.profileDao().get() }).isNotNull()
            assertThat(withContext(Dispatchers.IO) { db.weightEntryDao().all() }.single().kg).isEqualTo(92.4)
            assertThat(CorruptionState.marked(ctx.filesDir)).isFalse()
            assertThat(CorruptionState.blocked()).isFalse()
            assertThat(s.current().onboardingDone).isTrue()
            // The damaged copy is still there, byte for byte (A-1).
            assertThat(copy.readBytes()).isEqualTo(fixture)
            // And backups work again.
            assertThat(backup.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        }

    @Test
    fun `F70_G1 the start check moves it aside before Room opens - as KalilApplication does`() = runBlocking {
        val fixture = garbledFixture()
        assertThat(DatabaseVersionGuard.isDamaged(ctx)).isTrue()
        CorruptionState.attach(ctx.filesDir)
        CorruptionState.flag(ctx.filesDir) // the app returns early on this (A-2 b)
        assertThat(CorruptionState.marked(ctx.filesDir)).isTrue()
        val result = withContext(Dispatchers.IO) {
            CorruptionState.moveAside(ctx.filesDir, ctx.getDatabasePath(KalilDatabase.NAME))
        } as CorruptMover.Result.Moved
        assertThat(File(result.dir, KalilDatabase.NAME).readBytes()).isEqualTo(fixture)
        assertThat(ctx.getDatabasePath(KalilDatabase.NAME).exists()).isFalse()
        assertThat(CorruptionState.corruptedAt(ctx.filesDir)).isEqualTo(result.at)
        assertThat(DatabaseVersionGuard.isDamaged(ctx)).isFalse() // nothing left to find
        // Room's callback, called on the same (already moved) file, finds nothing more to move.
        assertThat(CorruptionState.moveAside(ctx.filesDir, ctx.getDatabasePath(KalilDatabase.NAME)))
            .isEqualTo(CorruptMover.Result.NoFile)
        assertThat(CorruptionState.dir(ctx.filesDir).listFiles()!!.count { it.isDirectory }).isEqualTo(1)
    }

    @Test
    fun `F70_I1 A-5 the callback called directly on an open database moves it and never deletes the data`() =
        runBlocking {
            val db = open()
            withContext(Dispatchers.IO) { BackupSeed.seed(db) }
            val helper = db.openHelper
            val sqlite = withContext(Dispatchers.IO) { helper.writableDatabase }
            withContext(Dispatchers.IO) { sqlite.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
            val bytes = ctx.getDatabasePath(KalilDatabase.NAME).readBytes()
            val callback = SafeCallback(
                object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(KalilDatabase.VERSION) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, from: Int, to: Int) = Unit
                },
                ctx.filesDir,
            )
            withContext(Dispatchers.IO) { callback.onCorruption(sqlite) }
            val copy = File(CorruptionState.newestCopy(ctx.filesDir), KalilDatabase.NAME)
            assertThat(copy.readBytes()).isEqualTo(bytes)
            assertThat(CorruptionState.marked(ctx.filesDir)).isTrue()
            // The copy is a working database with his data in it.
            android.database.sqlite.SQLiteDatabase.openDatabase(
                copy.path,
                null,
                android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
            ).use { c ->
                c.rawQuery("SELECT COUNT(*) FROM weight_entry", null).use {
                    it.moveToFirst()
                    assertThat(it.getInt(0)).isEqualTo(1)
                }
            }
        }

    @Test
    fun `F70_R1 A-23 start over - the first-run restore offer, the copy kept, the integrity question not answered`() =
        runBlocking {
            val fixture = garbledFixture()
            CorruptionState.attach(ctx.filesDir)
            withContext(Dispatchers.IO) {
                CorruptionState.moveAside(ctx.filesDir, ctx.getDatabasePath(KalilDatabase.NAME))
            }
            val db = open()
            val s = settings("start").apply {
                setBackupFolder(URI)
                setOnboardingDone(true)
            }
            val local = testLocal().apply { setLastBackupCounts(mapOf("food_entry" to 40, "weight_entry" to 12)) }
            val folder = tmp.newFolder("empty")
            val backup = service(db, s, local, folder)
            val recovery =
                CorruptRecovery(ctx, s, RestoreService(db, backup, s, { FileBackupFolder(folder) }, clock), local)
            assertThat(recovery.latest()).isNull() // "No backup in the folder"

            recovery.startOver()

            assertThat(CorruptionState.marked(ctx.filesDir)).isFalse()
            assertThat(s.current().onboardingDone).isFalse()
            assertThat(s.onboardingProgress()!!.step).isEqualTo(OnboardingStep.WELCOME) // the restore offer
            assertThat(local.lastBackupCounts()).isEqualTo(mapOf("food_entry" to 40, "weight_entry" to 12))
            assertThat(File(CorruptionState.newestCopy(ctx.filesDir), KalilDatabase.NAME).readBytes())
                .isEqualTo(fixture)
            // The empty app's first automatic backup still pauses on "fewer rows than the last backup" (G12-23).
            assertThat(backup.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED))
        }

    @Test
    fun `BUG-177 start over unadopts the data repo - the empty phone never pushes over GitHub's snapshot`() =
        runBlocking {
            val t = TestDb().also { phones += it }
            val s = settings("bug177").apply { setDataRepo(REPO) }
            val local = testLocal().apply {
                adopt(REPO)
                advancePushCursor(null, 1_000L, snapshot = true, epoch = pushEpoch())
            }
            val backup = BackupService(ctx, t.db, clock, t.dayClock, s, local) { error("no folder") }
            val recovery =
                CorruptRecovery(ctx, s, RestoreService(t.db, backup, s, { error("no folder") }, clock), local)

            recovery.startOver()

            // SM-D-05: not adopted = the next push asks Restore/Replace (SyncService.firstPushRefusal), never writes.
            assertThat(local.isAdopted(REPO)).isFalse()
            assertThat(local.pushCursor()).isNull()
            assertThat(local.snapshotCursor()).isNull()
            assertThat(s.current().dataRepo).isEqualTo(REPO) // the link details stay: he only confirms again
        }

    @Test
    fun `F70_G1 A-4 the share hands over the kept copy - a non-empty wal zipped with it - via the FileProvider`() =
        runBlocking {
            val dir = File(ctx.filesDir, "corrupt/20261206-081500").apply { mkdirs() }
            File(dir, KalilDatabase.NAME).writeBytes(byteArrayOf(1, 2, 3))
            val t = TestDb().also { phones += it }
            val s = settings("share")
            val local = testLocal()
            val backup = BackupService(ctx, t.db, clock, t.dayClock, s, local) { error("no folder") }
            val recovery =
                CorruptRecovery(ctx, s, RestoreService(t.db, backup, s, { error("no folder") }, clock), local)
            val plain = recovery.shareFile()!!
            assertThat(plain).isEqualTo(File(dir, KalilDatabase.NAME))
            File(dir, "${KalilDatabase.NAME}-wal").writeBytes(byteArrayOf(4, 5))
            val zip = recovery.shareFile()!!
            assertThat(zip.name).isEqualTo(CorruptRecovery.ZIP)
            val names = java.util.zip.ZipFile(zip).use { z -> z.entries().toList().map { it.name } }
            assertThat(names).containsExactly(KalilDatabase.NAME, "${KalilDatabase.NAME}-wal")
            val intent = app.kalil.diagnostics.CrashLog.shareIntent(ctx, zip, "application/zip")
            val send = intent.getParcelableExtra(
                android.content.Intent.EXTRA_INTENT,
                android.content.Intent::class.java,
            )!!
            val uri = send.getParcelableExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)!!
            assertThat(uri.path).contains("/corrupt/")
        }

    /** T634 R-1: [build] a real Kalil database, close it, and keep it as the newest damaged copy in [kept]. */
    private suspend fun keep(kept: File, build: suspend (KalilDatabase) -> Unit) {
        val db = KalilDatabaseFactory.create(ctx)
        build(db)
        db.close()
        val file = ctx.getDatabasePath(KalilDatabase.NAME)
        CorruptMover.SIDE_FILES.forEach { File(file.path + it).delete() } // the close checkpointed the WAL
        file.copyTo(kept, overwrite = true)
        ctx.deleteDatabase(KalilDatabase.NAME)
    }

    @Test
    fun `T634_R1 D-79 the copy is offered for sharing only when it is readable and holds no medication data`() =
        runBlocking {
            val dir = File(ctx.filesDir, "corrupt/20261206-081500")
            val kept = File(dir, KalilDatabase.NAME)
            val t = TestDb().also { phones += it }
            val s = settings("r1")
            val local = testLocal()
            val backup = BackupService(ctx, t.db, clock, t.dayClock, s, local) { error("no folder") }
            val recovery =
                CorruptRecovery(ctx, s, RestoreService(t.db, backup, s, { error("no folder") }, clock), local)
            assertThat(recovery.shareAllowed()).isFalse() // no copy kept: nothing to share
            dir.mkdirs()
            kept.writeBytes(byteArrayOf(1, 2, 3))
            assertThat(recovery.shareAllowed()).isFalse() // unreadable: it may hold module data - treated as on
            keep(kept) { BackupSeed.seed(it) }
            assertThat(recovery.shareAllowed()).isTrue() // readable, the module never turned on
            keep(kept) {
                BackupSeed.seed(it)
                BackupSeed.seedV4(it)
            }
            assertThat(recovery.shareAllowed()).isFalse() // the module is on
            keep(kept) {
                BackupSeed.seed(it)
                BackupSeed.seedV4(it)
                it.medSettingsDao().upsert(it.medSettingsDao().get()!!.copy(enabled = false))
            }
            assertThat(recovery.shareAllowed()).isFalse() // off, but its medications are still in the file
            keep(kept) {
                BackupSeed.seed(it)
                it.medSettingsDao().upsert(
                    app.kalil.data.entity.MedSettingsEntity(createdAt = 1, updatedAt = 2, enabled = false),
                )
            }
            assertThat(recovery.shareAllowed()).isTrue() // turned off with nothing kept
            val before = kept.readBytes()
            recovery.shareAllowed()
            assertThat(dir.list()!!.toList()).containsExactly(KalilDatabase.NAME) // the check never opens the kept copy
            assertThat(kept.readBytes()).isEqualTo(before)
            assertThat(File(ctx.cacheDir, "corrupt-check").exists()).isFalse()
        }

    private companion object {
        const val URI = "content://k"
        const val REPO = "owner/kalil-data"
        const val HEADER = 100
        const val PAGE = 4096
        const val GARBLE_SEED = 12L
    }
}
