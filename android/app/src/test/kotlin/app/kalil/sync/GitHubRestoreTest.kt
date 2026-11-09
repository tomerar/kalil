package app.kalil.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.data.TestDb
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/** T051: a fresh install restores from kalil-data's snapshot; repo + token saved only after success. */
@RunWith(AndroidJUnit4::class)
class GitHubRestoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val oldPhone = TestDb()
    private val newPhone = TestDb()
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }

    @After fun close() {
        oldPhone.close()
        newPhone.close()
        server.close()
    }

    @Test
    fun `F02_G2 scan, restore, then sync settings saved - bad token and missing snapshot reported`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = tmp.newFolder()

        fun settings(name: String) = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                File(dir, name)
            },
        )
        BackupSeed.seed(oldPhone.db)
        val oldBackup =
            BackupService(
                ctx,
                oldPhone.db,
                oldPhone.clock,
                oldPhone.dayClock,
                settings("old.preferences_pb"),
                testLocal(),
            ) {
                error("no folder")
            }

        AeadConfig.register()
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val secrets =
            SecretStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(dir, "k.preferences_pb")
                },
                aead,
            )
        val newSettings = settings("new.preferences_pb")
        val newBackup =
            BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, newSettings, testLocal()) {
                error("no folder")
            }
        val restore =
            RestoreService(newPhone.db, newBackup, newSettings, { error("no folder") }, newPhone.clock, secrets)
        val factory = GitHubClientFactory {
            token,
            repo,
            ->
            GitHubClient(OkHttpClient(), token, repo, baseUrl = server.url("/").toString())
        }
        val adoption = newBackup.local
        val gh = GitHubRestore(factory, restore, newBackup, secrets)

        assertThat(gh.scan("o/r", "t0k")).isEqualTo(ScanResult.NotFound)
        fake.externalCommit(DataRepoExporter.SNAPSHOT, oldBackup.exportJson())

        val found = gh.scan("https://github.com/o/r", "t0k") as ScanResult.Found
        assertThat(found.meals).isEqualTo(1)
        assertThat(newSettings.current().dataRepo).isNull() // nothing saved before the restore
        gh.restore(found.backup, RestoreMode.REPLACE, "https://github.com/o/r", "t0k")

        assertThat(newBackup.serializer().snapshot()).isEqualTo(oldBackup.serializer().snapshot())
        assertThat(newSettings.current().onboardingDone).isTrue()
        assertThat(newSettings.current().dataRepo).isEqualTo("o/r")
        assertThat(secrets.get(SecretKey.GITHUB_TOKEN)).isEqualTo("t0k")
        assertThat(adoption.isAdopted("o/r")).isTrue() // restored → this phone may push
        // SM-D-10: the key he just typed is never asked for again.
        assertThat(newSettings.current().keysPrompt).isFalse()

        fake.tokenOk = false
        assertThat(gh.scan("o/r", "bad")).isEqualTo(ScanResult.Unauthorized)
    }
}
