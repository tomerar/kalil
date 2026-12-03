package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** US2 independent test, in code: data written on one install comes back on a fresh one. */
@RunWith(AndroidJUnit4::class)
class RestoreServiceTest {
    @get:Rule val tmp = TemporaryFolder()
    private val oldPhone = TestDb()
    private val newPhone = TestDb()

    @After fun close() {
        oldPhone.close()
        newPhone.close()
    }

    @Test
    fun `F02_G1 fresh install restores everything from the folder and completes onboarding`() = runTest {
        val folder = tmp.newFolder("Kalil")

        fun settings(name: String) = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile(name).also { it.delete() } },
        )
        val oldSettings = settings("old.preferences_pb").apply { setBackupFolder("content://k") }
        BackupSeed.seed(oldPhone.db)
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        BackupService(ctx, oldPhone.db, oldPhone.clock, oldPhone.dayClock, oldSettings, testLocal()) {
            FileBackupFolder(folder)
        }.backUpToFolder()

        val newSettings = settings("new.preferences_pb")
        val newBackup =
            BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, newSettings, testLocal()) {
                FileBackupFolder(folder)
            }
        val restore = RestoreService(newPhone.db, newBackup, newSettings, { FileBackupFolder(folder) }, newPhone.clock)

        assertThat(restore.hasLocalData()).isFalse()
        val found = restore.scanFolder("content://k") as ScanResult.Found
        assertThat(found.meals).isEqualTo(1) // e2 is a tombstone
        assertThat(found.weighIns).isEqualTo(1)
        restore.restore(found.backup, RestoreMode.REPLACE, fromFolderUri = "content://k")

        assertThat(newBackup.serializer().snapshot()).isEqualTo(
            BackupService(ctx, oldPhone.db, oldPhone.clock, oldPhone.dayClock, oldSettings, testLocal()) {
                FileBackupFolder(folder)
            }.serializer().snapshot(),
        )
        assertThat(newSettings.current().onboardingDone).isTrue()
        assertThat(newSettings.current().backupFolderUri).isEqualTo("content://k")
        assertThat(newBackup.local.adoptedFolder()).isEqualTo("content://k")
    }

    @Test
    fun `F02_M3 replace keeps a safety snapshot first - listed, restorable, deletable`() = runTest {
        val folder = tmp.newFolder("K2")
        val settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    tmp.newFile("x.preferences_pb").also { it.delete() }
                },
            )
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        BackupSeed.seed(newPhone.db)
        val backup =
            BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, settings, testLocal()) {
                FileBackupFolder(folder)
            }
        val restore = RestoreService(newPhone.db, backup, settings, { FileBackupFolder(folder) }, newPhone.clock)
        val empty = BackupSerializer(oldPhone.db, oldPhone.clock, "t", "t").run { parse(export()) }
        restore.restore(empty, RestoreMode.REPLACE)
        val safety = java.io.File(ctx.filesDir, RestoreService.SAFETY_DIR).listFiles()!!.single()
        val kept = backup.serializer().parse(safety.readText())
        assertThat(kept.data.weightEntries.single().kg).isEqualTo(92.4)
        assertThat(newPhone.db.weightEntryDao().all()).isEmpty()

        // T256 (A9): Settings › Backups lists the safety copy, can restore it and delete it.
        val copies = restore.safetyCopies()
        assertThat(copies).hasSize(1)
        assertThat(copies.single().bytes).isGreaterThan(0L)
        val parsed = restore.parseSafetyCopy(copies.single().name)!!
        restore.restore(parsed, RestoreMode.REPLACE)
        assertThat(newPhone.db.weightEntryDao().all().single().kg).isEqualTo(92.4)
        // Another Replace keeps a new copy and never removes the older one, even within the same second.
        restore.restore(empty, RestoreMode.REPLACE)
        assertThat(restore.safetyCopies()).hasSize(2)
        assertThat(restore.parseSafetyCopy("../settings.preferences_pb")).isNull() // only its own files
        assertThat(restore.deleteSafetyCopy("../x")).isFalse()
        restore.safetyCopies().forEach { assertThat(restore.deleteSafetyCopy(it.name)).isTrue() }
        assertThat(restore.safetyCopies()).isEmpty()
    }

    @Test
    fun `F46_B3 A-1 a phone with only module rows keeps a safety copy before a Replace with module data`() = runTest {
        val folder = tmp.newFolder("K9")
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("m.preferences_pb").also { it.delete() }
            },
        )
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        java.io.File(ctx.filesDir, RestoreService.SAFETY_DIR).deleteRecursively()
        BackupSeed.seedV4(newPhone.db) // module rows only — no profile, no food, no weight
        newPhone.db.stepDayDao().clear()
        val backup = BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, settings, testLocal()) {
            FileBackupFolder(folder)
        }
        val restore = RestoreService(newPhone.db, backup, settings, { FileBackupFolder(folder) }, newPhone.clock)
        BackupSeed.seedV4(oldPhone.db)
        oldPhone.db.medicationDao().upsert(oldPhone.db.medicationDao().get("med1")!!.copy(name = "Example B"))
        val incoming = BackupSerializer(oldPhone.db, oldPhone.clock, "t", "t").run { parse(export()) }
        assertThat(incoming.meta.carriesModule).isTrue()
        restore.restore(incoming, RestoreMode.REPLACE)
        val safety = java.io.File(ctx.filesDir, RestoreService.SAFETY_DIR).listFiles()!!.single()
        val kept = backup.serializer().parse(safety.readText())
        assertThat(kept.data.medications.map { it.name }).contains("תרופה לדוגמה")
        assertThat(newPhone.db.medicationDao().get("med1")!!.name).isEqualTo("Example B")
    }

    @Test
    fun `F02_M4 the safety copy is also written into the backup folder (an uninstall can't take it)`() = runTest {
        val folder = tmp.newFolder("K3")
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("y.preferences_pb").also { it.delete() }
            },
        )
        settings.setBackupFolder("content://k3")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        BackupSeed.seed(newPhone.db)
        val backup =
            BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, settings, testLocal()) {
                FileBackupFolder(folder)
            }
        val restore = RestoreService(newPhone.db, backup, settings, { FileBackupFolder(folder) }, newPhone.clock)
        val empty = BackupSerializer(oldPhone.db, oldPhone.clock, "t", "t").run { parse(export()) }
        restore.restore(empty, RestoreMode.REPLACE)
        val mirrored = java.io.File(folder, RestoreService.SAFETY_DIR).listFiles()!!.single()
        assertThat(backup.serializer().parse(mirrored.readText()).data.weightEntries.single().kg).isEqualTo(92.4)
    }

    @Test
    fun `F02_U1 a backup says which Kalil wrote it - read back on restore, absent in old files`() = runTest {
        BackupSeed.seed(oldPhone.db)
        val beta = BackupSerializer(oldPhone.db, oldPhone.clock, "1.1.0", "d", appId = "app.kalil.beta")
        assertThat(beta.parse(beta.export()).meta.appId).isEqualTo("app.kalil.beta")
        val old = BackupSerializer(oldPhone.db, oldPhone.clock, "0.7.0", "d")
        assertThat(old.parse(old.export()).meta.appId).isEmpty()
        assertThat(app.kalil.ui.onboarding.appName("app.kalil.beta")).isEqualTo(app.kalil.R.string.app_name_beta)
        assertThat(app.kalil.ui.onboarding.appName("app.kalil.dev")).isEqualTo(app.kalil.R.string.app_name_alpha)
    }

    private fun kotlinx.coroutines.test.TestScope.newPhone(): Pair<BackupService, RestoreService> {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                java.io.File(tmp.newFolder(), "s.preferences_pb")
            },
        )
        lastSettings = settings
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val backup = BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, settings, testLocal()) {
            error("no folder")
        }
        return backup to RestoreService(newPhone.db, backup, settings, { error("no folder") }, newPhone.clock)
    }

    private var lastSettings: SettingsStore? = null

    private suspend fun oldBackup(): ParsedBackup {
        BackupSeed.seed(oldPhone.db)
        val s = BackupSerializer(oldPhone.db, oldPhone.clock, "1.4.0", "old")
        return s.parse(s.export())
    }

    @Test
    fun `F28_M1 SM-D-09 restore takes the data lock - it never runs while a backup or push reads`() = runTest {
        val parsed = oldBackup()
        val (backup, restore) = newPhone()
        val release = CompletableDeferred<Unit>()
        val reading = CompletableDeferred<Unit>()
        val holder = launch {
            backup.dataMutex.withLock("a backup reading its snapshot") {
                reading.complete(Unit)
                release.await()
            }
        }
        reading.await()
        val job = async { restore.restore(parsed, RestoreMode.REPLACE) } // main thread: the language step needs it
        delay(WAIT_MS)
        assertThat(job.isCompleted).isFalse()
        assertThat(newPhone.db.foodEntryDao().all()).isEmpty() // nothing changed under the reader
        release.complete(Unit)
        job.await()
        holder.join()
        assertThat(newPhone.db.foodEntryDao().all()).isNotEmpty()
    }

    @Test
    fun `SM-D-11 a restore cut short resumes from its own copy at the next start`() = runTest {
        val parsed = oldBackup()
        val (backup, restore) = newPhone()
        // The process dies while the restore waits: only the copy in restore-pending is left.
        val held = CompletableDeferred<Unit>()
        val holder = launch { backup.dataMutex.withLock("push") { held.await() } }
        while (!backup.dataMutex.isLocked) delay(1)
        val cut = async {
            restore.restore(parsed, RestoreMode.REPLACE, adoptRepo = "owner/kalil-data")
        }
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pending = java.io.File(ctx.filesDir, "${RestoreService.PENDING_DIR}/job.properties")
        while (!pending.exists()) delay(1) // the copy is saved; now it waits for the lock
        delay(WAIT_MS)
        cut.cancel()
        held.complete(Unit)
        holder.join()
        assertThat(newPhone.db.profileDao().get()).isNull()

        // Next start: the same install resumes it — data, onboarding and the adopted repo, idempotently.
        val report = restore.resumePending()
        assertThat(report).isNotNull()
        assertThat(newPhone.db.profileDao().get()).isNotNull()
        assertThat(backup.local.isAdopted("owner/kalil-data")).isTrue()
        assertThat(restore.resumePending()).isNull() // done: nothing left to resume
    }

    @Test
    fun `B1 after a restore the write clock stamps newer than every restored row`() = runTest {
        BackupSeed.seed(oldPhone.db)
        val future = oldPhone.clock.millis() + 86_400_000L
        val e = oldPhone.db.foodEntryDao().get("e1")!!
        oldPhone.db.foodEntryDao().upsert(e.copy(updatedAt = future))
        val parsed = BackupSerializer(oldPhone.db, oldPhone.clock, "1.4.0", "old").let { it.parse(it.export()) }
        val (backup, _) = newPhone()
        val clock = app.kalil.data.repo.WriteClock(newPhone.dayClock, newPhone.db)
        clock.stamp() // anchored on the empty new phone, before the restore
        val restore = RestoreService(
            newPhone.db,
            backup,
            lastSettings!!,
            { error("no folder") },
            newPhone.clock,
            writeClock = clock,
        )
        restore.restore(parsed, RestoreMode.MERGE)
        assertThat(clock.stamp()).isGreaterThan(future)
    }

    @Test
    fun `F28_G1 SM-D-07 every restore clears the push cursors`() = runTest {
        val parsed = oldBackup()
        val (backup, restore) = newPhone()
        backup.local.advancePushCursor(null, 5L, snapshot = true)
        restore.restore(parsed, RestoreMode.MERGE)
        assertThat(backup.local.pushCursor()).isNull()
        assertThat(backup.local.snapshotCursor()).isNull()
    }

    @Test
    fun `SM-D-08 a smaller Replace restore is the new baseline - backups don't pause`() = runTest {
        val parsed = oldBackup()
        val (backup, restore) = newPhone()
        backup.local.setLastBackupCounts(mapOf("food_entry" to 400, "weight_entry" to 90, "water_entry" to 900))
        restore.restore(parsed, RestoreMode.REPLACE)
        assertThat(backup.local.lastBackupCounts()).isEqualTo(backup.liveCounts())
        assertThat(app.kalil.core.backup.DataIntegrity.suspicious(backup.local.lastBackupCounts(), backup.liveCounts()))
            .isFalse()
    }

    @Test
    fun `F42_R2 008 D-75 a PENDING photo entry restored from a backup is still PENDING`() = runTest {
        BackupSeed.seed(oldPhone.db)
        val e = oldPhone.db.foodEntryDao().get("e1")!!
        oldPhone.db.foodEntryDao().upsert(e.copy(aiStatus = app.kalil.core.model.AiStatus.PENDING))
        val s = BackupSerializer(oldPhone.db, oldPhone.clock, "1.2.0", "old")
        val (_, restore) = newPhone()
        restore.restore(s.parse(s.export()), RestoreMode.REPLACE)
        // Regression (red on 1.6.0, whose restore sweep made it FAILED).
        assertThat(newPhone.db.foodEntryDao().get("e1")!!.aiStatus).isEqualTo(app.kalil.core.model.AiStatus.PENDING)
        // Merge too.
        newPhone.db.foodEntryDao().upsert(newPhone.db.foodEntryDao().get("e1")!!.copy(updatedAt = 0))
        restore.restore(s.parse(s.export()), RestoreMode.MERGE)
        assertThat(newPhone.db.foodEntryDao().get("e1")!!.aiStatus).isEqualTo(app.kalil.core.model.AiStatus.PENDING)
    }

    @Test
    fun `SM-D-10 no Claude repo - no key to ask for after a restore`() = runTest {
        val parsed = oldBackup() // no settings → no repo
        val (backup, restore) = newPhone()
        restore.restore(parsed, RestoreMode.REPLACE)
        assertThat(lastSettings!!.current().keysPrompt).isFalse()
        assertThat(backup.local.pushCursor()).isNull()
    }

    private companion object {
        const val WAIT_MS = 300L
    }
}
