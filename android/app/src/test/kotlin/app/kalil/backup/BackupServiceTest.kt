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
            factory,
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
        val latest = File(root, "kalil-latest.json").readText()
        val parsed = svc.serializer().parse(latest)
        assertThat(parsed.data.weightEntries.single().kg).isEqualTo(92.4)
        assertThat(parsed.meta.exportedAt).endsWith("+07:00")
        assertThat(File(root, "daily/kalil-2026-11-07.json").exists()).isTrue()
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
        File(root, "kalil-latest.json").writeText(otherJson)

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
    fun `SM-D-01 reinstall with an older DB never overwrites a newer folder backup`() = runTest {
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

    private class FakeLegacy(private val legacy: LegacyDeviceLocal, private val update: Boolean) : LegacySource {
        override suspend fun read() = legacy

        override suspend fun clear(fresh: Boolean) = Unit

        override fun isPackageUpdate() = update
    }

    private companion object {
        /** This app's own latest file (unit tests run as the debug app). */
        const val OWN_LATEST = FolderBackupWriter.LATEST
    }

    @Test
    fun `newer-format backup in the folder is never overwritten`() = runTest {
        val root = tmp.newFolder("Newer")
        val newer = """{"app":"kalil","formatVersion":99,"data":{}}"""
        File(root, "kalil-latest.json").writeText(newer)
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setBackupFolder("content://newer")
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.NEWER_FORMAT_IN_FOLDER))
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo(newer)
    }

    @Test
    fun `settings travel in the backup`() = runTest {
        val root = tmp.newFolder("S")
        val (svc, settings) = service { FileBackupFolder(root) }
        settings.setTheme(app.kalil.data.settings.ThemeMode.DARK)
        settings.setBackupFolder("content://s")
        svc.backUpToFolder()
        val parsed = svc.serializer().parse(File(root, "kalil-latest.json").readText())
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
        val good = File(root, "kalil-latest.json").readText()

        t.db.foodItemDao().clear() // e.g. a broken migration
        t.db.foodEntryDao().clear()
        svc.checkIntegrity()
        assertThat(settings.current().lastBackupError).isEqualTo("INTEGRITY_PAUSED") // Today banner at once
        assertThat(svc.backUpToFolder()).isEqualTo(BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED))
        assertThat(File(root, "kalil-latest.json").readText()).isEqualTo(good)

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
}
