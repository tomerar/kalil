package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.local.LegacyDeviceLocal
import app.kalil.data.local.LegacySource
import app.kalil.data.settings.BackupLayer
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class BackupServiceTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()

    @After fun close() = t.close()

    private fun TestScope.service(
        local: DeviceLocalStore = testLocal(),
        factory: BackupFolderFactory,
    ): Pair<BackupService, SettingsStore> {
        val file = File(tmp.newFolder(), "settings.preferences_pb")
        val settings = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })
        return BackupService(
            ApplicationProvider.getApplicationContext(),
            t.db,
            t.clock,
            t.dayClock,
            settings,
            local,
            folderFactory = factory,
        ) to
            settings
    }

    @Test
    fun `no folder chosen - nothing written`() = runTest {
        val (svc, _) = service { error("must not open") }
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.NoFolder)
    }

    @Test
    fun `writes a restorable backup and records success`() = runTest {
        BackupSeed.seed(t.db)
        val root = tmp.newFolder("Kalil")
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://fake")
        val outcome = svc.backUpToFolder()
        assertThat(outcome).isInstanceOf(BackupOutcome.Written::class.java)
        val latest = File(root, OWN_LATEST).readText()
        val parsed = svc.serializer().parse(latest)
        assertThat(parsed.data.weightEntries.single().kg).isEqualTo(92.4)
        assertThat(parsed.meta.exportedAt).endsWith("+07:00")
        assertThat(File(root, "daily/${OWN_LATEST.removeSuffix("-latest.json")}-2026-11-07.json").exists()).isTrue()
        assertThat(settings.current().lastBackupAt).containsKey(BackupLayer.FOLDER)
    }

    @Test
    fun `broken folder records an error for the Today banner`() = runTest {
        val (svc, settings) = service { throw IOException("folder deleted") }
        settings.setBackupFolder("content://gone")
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_UNAVAILABLE))
        assertThat(settings.current().lastBackupError).isEqualTo("FOLDER_UNAVAILABLE")
    }

    @Test
    fun `first backup into a folder that already has one keeps it as kalil-previous`() = runTest {
        val root = tmp.newFolder("Shared")
        val other = TestDb()
        BackupSeed.seed(other.db)
        val otherJson = BackupSerializer(other.db, other.clock, "0.1.0", "other").export()
        other.close()
        File(root, OWN_LATEST).writeText(otherJson)

        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://shared")
        // G3: another install's file → nothing written until he chooses; "Replace with this phone" keeps it first.
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA))
        assertThat(svc.replaceFolderWithThisPhone()).isInstanceOf(BackupOutcome.Written::class.java)
        val previous = root.listFiles()!!.single { it.name.startsWith("kalil-previous-") }
        assertThat(previous.readText()).isEqualTo(otherJson)
        // Second backup: folder is adopted, no extra copies.
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(root.listFiles()!!.count { it.name.startsWith("kalil-previous-") }).isEqualTo(1)
    }

    /** The owner's real backup, written by another (older) install of the same app. */
    private suspend fun ownersBackup(root: File, installId: String?): String {
        val other = TestDb()
        app.kalil.qa.Personas.seed(other.db, app.kalil.qa.Personas.Persona.STEADY_30)
        val json = BackupSerializer(other.db, other.clock, "1.3.0", "old", installId = installId.orEmpty()).export()
        other.close()
        File(root, OWN_LATEST).writeText(json)
        return json
    }

    @Test
    fun `F28_B1 SM-D-01 reinstall with an older DB never overwrites a newer folder backup`() = runTest {
        val root = tmp.newFolder("Kalil")
        val good = ownersBackup(root, installId = "the-old-install")
        BackupSeed.seed(t.db) // Auto Backup brought back an older, smaller database (and the folder setting)
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://kalil")
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA))
        assertThat(svc.backUpToFolder(ownerConfirmed = true))
            .isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA)) // not even "Back up now"
        assertThat(File(root, OWN_LATEST).readText()).isEqualTo(good)
        assertThat(root.list()!!.toList()).containsExactly(OWN_LATEST) // nothing else written
        assertThat(settings.current().lastBackupError).isEqualTo("FOLDER_HAS_DATA")
    }

    @Test
    fun `G3 restore from the folder adopts its file - then backups write again`() = runTest {
        val root = tmp.newFolder("Kalil")
        ownersBackup(root, installId = "the-old-install")
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://kalil")
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA))
        val restore = RestoreService(t.db, svc, settings, { FileBackupFolder(root) }, t.clock)
        val found = restore.scanFolder("content://kalil") as ScanResult.Found
        restore.restore(found.backup, RestoreMode.MERGE, fromFolderUri = "content://kalil")
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(svc.serializer().parse(File(root, OWN_LATEST).readText()).meta.installId)
            .isEqualTo(svc.local.installId())
    }

    @Test
    fun `G3 keep separate writes this install's own files and never touches the other one`() = runTest {
        val root = tmp.newFolder("Kalil")
        val good = ownersBackup(root, installId = "the-old-install")
        val dir = tmp.newFolder()
        val local = DeviceLocalStore(dir)
        val (svc, settings) = service(local) { FileBackupFolder(root) }
        settings.setBackupFolder("content://kalil")
        assertThat(svc.keepSeparate()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(File(root, OWN_LATEST).readText()).isEqualTo(good)
        val own = root.list()!!.single { it.endsWith("-latest.json") && it != OWN_LATEST }
        assertThat(own).contains(local.installId().take(8))
        // F28 (B6): an app update later keeps the answer — still separate, the other file still untouched.
        val (updated, updatedSettings) = service(DeviceLocalStore(dir, FakeLegacy(LegacyDeviceLocal(), true))) {
            FileBackupFolder(root)
        }
        updatedSettings.setBackupFolder("content://kalil")
        assertThat(updated.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(File(root, OWN_LATEST).readText()).isEqualTo(good)
    }

    @Test
    fun `F28_B8 fresh 1_4 install - Keep separate - app update - still separate, the owner's file untouched`() =
        runTest {
            val root = tmp.newFolder("Kalil")
            val good = ownersBackup(root, installId = "the-old-install")
            val dir = tmp.newFolder()
            // A fresh install that Auto Backup filled with 1.3 keys (not an in-place update): never a real upgrade.
            val legacy = LegacyDeviceLocal(
                adoptedFolder = "content://kalil",
                deviceId = "d",
                backupCounts = mapOf(
                    "x" to 1,
                ),
            )
            val fresh = DeviceLocalStore(dir, FakeLegacy(legacy, update = false))
            val (svc, settings) = service(fresh) { FileBackupFolder(root) }
            settings.setBackupFolder("content://kalil")
            assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA))
            assertThat(svc.keepSeparate()).isInstanceOf(BackupOutcome.Written::class.java)
            val installId = fresh.installId()
            val own = root.list()!!.single { it.endsWith("-latest.json") && it != OWN_LATEST }
            val firstOwn = File(root, own).readText()

            // The app updates in place (lastUpdateTime > firstInstallTime) and the 1.3 keys are still around.
            app.kalil.data.repo.FoodRepository(t.db, t.dayClock).log(
                app.kalil.core.model.FoodSource.MANUAL,
                listOf(
                    app.kalil.data.repo.NewItem(
                        "After the update",
                        100.0,
                        150.0,
                        5.0,
                        20.0,
                        5.0,
                        app.kalil.core.model.ItemOrigin.MANUAL,
                    ),
                ),
            )
            val updated = DeviceLocalStore(dir, FakeLegacy(legacy, update = true))
            val (after, afterSettings) = service(updated) { FileBackupFolder(root) }
            afterSettings.setBackupFolder("content://kalil")
            assertThat(after.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
            assertThat(updated.installId()).isEqualTo(installId)
            assertThat(updated.realUpgrade()).isFalse()
            assertThat(updated.deviceId()).isNotEqualTo("d")
            assertThat(File(root, OWN_LATEST).readText()).isEqualTo(good) // still separate: never adopted
            assertThat(root.list()!!.filter { it.endsWith("-latest.json") }).containsExactly(OWN_LATEST, own)
            val nowOwn = File(root, own).readText()
            assertThat(nowOwn).isNotEqualTo(firstOwn)
            assertThat(nowOwn).contains("After the update")
            assertThat(root.list()!!.filter { it.startsWith("kalil-previous-") }).isEmpty()
        }

    @Test
    fun `G3 a 1_3 file is adopted once on a real upgrade, never on a fresh install`() = runTest {
        val root = tmp.newFolder("Kalil")
        ownersBackup(root, installId = null) // written by 1.3: no installId
        val upgraded = DeviceLocalStore(
            tmp.newFolder(),
            FakeLegacy(LegacyDeviceLocal(adoptedFolder = "content://kalil", deviceId = "d"), update = true),
        )
        val (svc, settings) = service(upgraded) { FileBackupFolder(root) }
        settings.setBackupFolder("content://kalil")
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(upgraded.deviceId()).isEqualTo("d")

        val root2 = tmp.newFolder("Kalil2")
        ownersBackup(root2, installId = null)
        // Same DataStore keys, but restored by Auto Backup onto a fresh install (no in-place update).
        val fresh = DeviceLocalStore(tmp.newFolder(), FakeLegacy(LegacyDeviceLocal(deviceId = "d"), update = false))
        val (svc2, settings2) = service(fresh) { FileBackupFolder(root2) }
        settings2.setBackupFolder("content://kalil2")
        assertThat(svc2.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA))
        assertThat(fresh.deviceId()).isNotEqualTo("d")
    }

    @Test
    fun `F28_B2 SM-D-02 alpha and beta share one folder - each writes its own files, restore lists both`() = runTest {
        val root = tmp.newFolder("Kalil")
        // Beta 1.3 (legacy names) and beta 1.4 (its own names) already use this folder.
        val beta = TestDb()
        BackupSeed.seed(beta.db)
        val beta13 = BackupSerializer(beta.db, beta.clock, "1.3.0", "b", appId = "app.kalil.beta").export()
        File(root, FolderBackupWriter.LATEST).writeText(beta13)
        File(root, "daily").mkdirs()
        File(root, "daily/kalil-2026-11-06.json").writeText(beta13)
        val beta14 =
            BackupSerializer(beta.db, beta.clock, "1.4.0", "b", appId = "app.kalil.beta", installId = "beta").export()
        File(root, "kalil-app.kalil.beta-latest.json").writeText(beta14)
        beta.close()

        app.kalil.qa.Personas.seed(t.db, app.kalil.qa.Personas.Persona.STEADY_30)
        t.advance(60_000) // this phone's backup is the newest
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://kalil")
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        // Neither of beta's files was touched (no copy needed: nothing of theirs is overwritten).
        assertThat(File(root, FolderBackupWriter.LATEST).readText()).isEqualTo(beta13)
        assertThat(File(root, "daily/kalil-2026-11-06.json").readText()).isEqualTo(beta13)
        assertThat(File(root, "kalil-app.kalil.beta-latest.json").readText()).isEqualTo(beta14)
        assertThat(root.list()!!.filter { it.startsWith("kalil-previous-") }).isEmpty()

        // Restore lists every app's file; the newest is suggested (DR-08), any other can be picked.
        val restore = RestoreService(t.db, svc, settings, { FileBackupFolder(root) }, t.clock)
        val found = restore.scanFolder("content://kalil") as ScanResult.Found
        assertThat(found.sourcePath).isEqualTo(OWN_LATEST)
        assertThat(found.others.map { it.path })
            .containsExactly("kalil-app.kalil.beta-latest.json", FolderBackupWriter.LATEST)
        assertThat(found.others.map { it.meta.appId }).containsExactly("app.kalil.beta", "app.kalil.beta")
        val picked = restore.scanFolder("content://kalil", pick = FolderBackupWriter.LATEST) as ScanResult.Found
        assertThat(picked.backup.meta.appVersion).isEqualTo("1.3.0")
    }

    /** A folder whose provider can't rename photos (or says it did and didn't). */
    private class PhotoRenameFails(private val real: BackupFolder, private val lies: Boolean) : BackupFolder by real {
        override fun rename(path: String, newName: String): Boolean =
            if (path.startsWith("photos/")) lies else real.rename(path, newName)
    }

    private fun oldPhoto(): File {
        val photo =
            File(
                ApplicationProvider.getApplicationContext<android.content.Context>().filesDir,
                "photos/2025/01/old.jpg",
            )
        photo.parentFile!!.mkdirs()
        photo.writeText("old")
        photo.setLastModified(t.clock.millis() - 400L * 24 * 60 * 60_000)
        return photo
    }

    @Test
    fun `F28_B3 SM-D-03 an unrenamable photo copy fails the backup and the photo stays on the phone`() = runTest {
        val root = tmp.newFolder("Kalil")
        val (svc, settings) = service { PhotoRenameFails(FileBackupFolder(root), lies = false) }
        settings.setBackupFolder("content://kalil")
        settings.setPhotoKeepDays(180)
        val photo = oldPhoto()
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.VERIFY_FAILED))
        assertThat(photo.exists()).isTrue()
        photo.delete()
    }

    @Test
    fun `F28_B3 SM-D-03 a phone photo is deleted only after its folder copy exists`() = runTest {
        val root = tmp.newFolder("Kalil")
        val (svc, settings) = service { PhotoRenameFails(FileBackupFolder(root), lies = true) }
        settings.setBackupFolder("content://kalil")
        settings.setPhotoKeepDays(180)
        val photo = oldPhoto()
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(File(root, "photos/2025/01/old.jpg").exists()).isFalse() // the provider lied
        assertThat(photo.exists()).isTrue()
        photo.delete()
    }

    @Test
    fun `SM-D-02 a newer schema is never overwritten, even with the same format`() = runTest {
        val root = tmp.newFolder("Kalil")
        val (svc, settings) = service { FileBackupFolder(root) }
        val newer = svc.exportJson().replace(
            "\"schemaVersion\":${BackupSerializer.BACKUP_SCHEMA}",
            "\"schemaVersion\":99",
        )
        File(root, OWN_LATEST).writeText(newer)
        settings.setBackupFolder("content://kalil")
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.NEWER_FORMAT_IN_FOLDER))
        assertThat(File(root, OWN_LATEST).readText()).isEqualTo(newer)
    }

    private class FakeLegacy(private val legacy: LegacyDeviceLocal, private val update: Boolean) : LegacySource {
        override suspend fun read() = legacy

        override suspend fun clear(fresh: Boolean) = Unit

        override fun isPackageUpdate() = update
    }

    private companion object {
        /** This app's own latest file (unit tests run as the debug app). */
        val OWN_LATEST = FolderBackupWriter.baseFor(app.kalil.BuildConfig.APPLICATION_ID) + "-latest.json"
    }

    @Test
    fun `newer-format backup in the folder is never overwritten`() = runTest {
        val root = tmp.newFolder("Newer")
        val newer = """{"app":"kalil","formatVersion":99,"data":{}}"""
        File(root, OWN_LATEST).writeText(newer)
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://newer")
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.NEWER_FORMAT_IN_FOLDER))
        assertThat(File(root, OWN_LATEST).readText()).isEqualTo(newer)
    }

    @Test
    fun `settings travel in the backup`() = runTest {
        val root = tmp.newFolder("S")
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setAppearance(app.kalil.data.settings.AppearanceSettings(mode = "DARK"))
        settings.setBackupFolder("content://s")
        svc.backUpToFolder()
        val parsed = svc.serializer().parse(File(root, OWN_LATEST).readText())
        // D-52: the retired AI fields stay in the shape (older Kalils read the file), with their defaults.
        assertThat(parsed.data.settings!!.geminiModel)
            .isEqualTo(app.kalil.data.settings.AppSettings.DEFAULT_GEMINI_MODEL)
        assertThat(parsed.data.settings!!.theme).isEqualTo("DARK")
    }

    @Test
    fun `F02_I2 R05 a database that suddenly lost its history never overwrites the good backup`() = runTest {
        val root = tmp.newFolder("Kalil")
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://fake")
        app.kalil.qa.Personas.seed(t.db, app.kalil.qa.Personas.Persona.STEADY_30)
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        val good = File(root, OWN_LATEST).readText()

        t.db.foodItemDao().clear() // e.g. a broken migration
        t.db.foodEntryDao().clear()
        svc.checkIntegrity()
        assertThat(settings.current().lastBackupError).isEqualTo("INTEGRITY_PAUSED") // Today banner at once
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED))
        assertThat(File(root, OWN_LATEST).readText()).isEqualTo(good)

        // The owner deleted on purpose and taps "Back up now": written, and the new size is the baseline.
        assertThat(svc.backUpToFolder(ownerConfirmed = true)).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
    }

    @Test
    fun `R07 old photos leave the phone only after a backup copied them, never the meals`() = runTest {
        val root = tmp.newFolder("Kalil")
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://fake")
        val photos = svc.photosRoot()
        val old = File(photos, "2025/01/old.jpg").apply {
            parentFile!!.mkdirs()
            writeText("old")
        }
        old.setLastModified(t.clock.millis() - 400L * 24 * 60 * 60_000)
        val fresh = File(photos, "2026/11/new.jpg").apply {
            parentFile!!.mkdirs()
            writeText("new")
        }
        fresh.setLastModified(t.clock.millis())

        svc.backUpToFolder() // keep forever (default): nothing removed
        assertThat(old.exists()).isTrue()
        settings.setPhotoKeepDays(180)
        svc.backUpToFolder()
        assertThat(old.exists()).isFalse()
        assertThat(fresh.exists()).isTrue()
        assertThat(File(root, "photos/2025/01/old.jpg").exists()).isTrue() // the copy in the folder stays
    }

    @Test
    fun `F42_E2 retention keep-days 1 keeps a 3-day-old pending photo, and drops it once it is finished`() = runTest {
        BackupSeed.seed(t.db)
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = File(ctx.filesDir, "photos/2026/11").apply { mkdirs() }
        val old = t.clock.millis() - 3 * 24 * 3_600_000L
        val waiting = File(dir, "pend.jpg").apply {
            writeBytes(byteArrayOf(1))
            setLastModified(old)
        }
        val other = File(dir, "done.jpg").apply {
            writeBytes(byteArrayOf(2))
            setLastModified(old)
        }
        val e1 = t.db.foodEntryDao().get("e1")!!
        t.db.foodEntryDao().upsert(
            e1.copy(id = "p1", photoPath = "photos/2026/11/pend.jpg", aiStatus = app.kalil.core.model.AiStatus.PENDING),
        )
        val root = tmp.newFolder("Kalil")
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://fake")
        settings.setIncludePhotos(true)
        settings.setPhotoKeepDays(1)
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        // Regression (red on 1.6.0): the pending photo is the only record of that meal — never removed (FR-E23).
        assertThat(waiting.exists()).isTrue()
        assertThat(other.exists()).isFalse() // an ordinary old photo, copied to the folder, goes as before
        // Finished → the next run may remove it (its copy is in the folder).
        t.db.foodEntryDao().upsert(
            t.db.foodEntryDao().get("p1")!!.copy(aiStatus = app.kalil.core.model.AiStatus.CONFIRMED),
        )
        t.advance(60_000)
        assertThat(svc.backUpToFolder()).isInstanceOf(BackupOutcome.Written::class.java)
        assertThat(waiting.exists()).isFalse()
        dir.deleteRecursively()
    }
}
