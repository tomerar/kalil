package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.BuildConfig
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * T580 (FR-L01, A-17): the one-time move from Kalil beta (`app.kalil.beta`, the public debug key) to the public app
 * (`app.kalil`, a private key). The install guide says: back up in beta → install Kalil next to it → choose the same
 * backup folder → restore. This pins that a folder holding ONLY the beta's file is found and restored by another app.
 */
@RunWith(AndroidJUnit4::class)
class T580MoveToPublicAppTest {
    @get:Rule val tmp = TemporaryFolder()
    private val beta = TestDb()
    private val phone = TestDb()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After fun close() {
        beta.close()
        phone.close()
    }

    private fun TestScope.settings(): SettingsStore = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.newFolder(), "s.preferences_pb") },
    )

    @Test
    fun `F57_R1 F13_M1 T580 A-17 a folder with only the beta's latest file is found and restored by the public app`() =
        runTest {
            assertThat(BuildConfig.APPLICATION_ID).isNotEqualTo(BETA) // the restoring app is another app id
            val root = tmp.newFolder("Kalil")
            app.kalil.qa.Personas.seed(beta.db, app.kalil.qa.Personas.Persona.STEADY_30)
            val file = "kalil-$BETA-latest.json"
            File(root, file).writeText(BackupSerializer(beta.db, beta.clock, "1.8.0", "beta", appId = BETA).export())
            assertThat(root.list()!!.toList()).containsExactly(file)

            val settings = settings()
            val backup = BackupService(
                ctx,
                phone.db,
                phone.clock,
                phone.dayClock,
                settings,
                testLocal(),
                DataMutex(),
                BackupFolderFactory { FileBackupFolder(root) },
            )
            val restore = RestoreService(phone.db, backup, settings, { FileBackupFolder(root) }, phone.clock)
            val found = restore.scanFolder("content://kalil") as ScanResult.Found
            assertThat(found.sourcePath).isEqualTo(file)
            assertThat(found.backup.meta.appId).isEqualTo(BETA)

            restore.restore(found.backup, RestoreMode.REPLACE, fromFolderUri = "content://kalil")

            assertThat(phone.db.profileDao().get()).isEqualTo(beta.db.profileDao().get())
            assertThat(
                phone.db.weightEntryDao().observeAll().first(),
            ).isEqualTo(beta.db.weightEntryDao().observeAll().first())
            // The beta's own file is never overwritten by the new app.
            assertThat(File(root, file).exists()).isTrue()
        }

    private companion object {
        const val BETA = "app.kalil.beta"
    }
}
