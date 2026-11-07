package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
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
    fun `fresh install restores everything from the folder and completes onboarding`() = runTest {
        val folder = tmp.newFolder("Kalil")

        fun settings(name: String) = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile(name).also { it.delete() } },
        )
        val oldSettings = settings("old.preferences_pb").apply { setBackupFolder("content://k") }
        BackupSeed.seed(oldPhone.db)
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        BackupService(ctx, oldPhone.db, oldPhone.clock, oldPhone.dayClock, oldSettings) {
            FileBackupFolder(folder)
        }.backUpToFolder()

        val newSettings = settings("new.preferences_pb")
        val newBackup =
            BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, newSettings) { FileBackupFolder(folder) }
        val restore = RestoreService(newPhone.db, newBackup, newSettings) { FileBackupFolder(folder) }

        assertThat(restore.hasLocalData()).isFalse()
        val found = restore.scanFolder("content://k") as ScanResult.Found
        assertThat(found.meals).isEqualTo(1) // e2 is a tombstone
        assertThat(found.weighIns).isEqualTo(1)
        restore.restore(found.backup, RestoreMode.REPLACE)

        assertThat(newBackup.serializer().snapshot()).isEqualTo(
            BackupService(ctx, oldPhone.db, oldPhone.clock, oldPhone.dayClock, oldSettings) {
                FileBackupFolder(folder)
            }.serializer().snapshot(),
        )
        assertThat(newSettings.current().onboardingDone).isTrue()
    }
}
