package app.kalil.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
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

/**
 * F1-01 (H6-1, S1 security): a `photoPath` that comes from a backup or a GitHub snapshot is checked. A path outside
 * `files/photos` (`../databases/…`) is dropped on restore (the meal stays, without a photo), never written to, and
 * never read for an upload; a malformed `logicalDay` never crashes the photo step after the restore committed.
 */
@RunWith(AndroidJUnit4::class)
class F101PhotoPathTraversalTest {
    @get:Rule val tmp = TemporaryFolder()
    private val oldPhone = TestDb()
    private val newPhone = TestDb()
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After fun close() {
        oldPhone.close()
        newPhone.close()
        server.close()
    }

    private fun entry(id: String, path: String, day: String = "2026-11-07") =
        FoodEntryEntity(id, T, T + 1, null, T, 420, day, MealSlot.LUNCH, FoodSource.PHOTO, path, AiStatus.CONFIRMED)

    @Test
    fun `F1-01 a traversal photoPath from a GitHub snapshot is dropped, nothing outside photos is written or read`() =
        runTest {
            val dir = tmp.newFolder()

            fun settings(name: String) = SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, name) },
            )
            // Outside files/photos: one file a crafted backup wants uploaded, one place it wants written.
            val secret = File(ctx.filesDir, "../f101-secret.jpg").apply { writeBytes("SECRET".toByteArray()) }
            val planted = File(ctx.filesDir, "../f101-planted.jpg").apply { delete() }
            BackupSeed.seed(oldPhone.db)
            oldPhone.db.foodEntryDao().upsert(entry("eread", "../f101-secret.jpg"))
            oldPhone.db.foodEntryDao().upsert(entry("ewrite", "../f101-planted.jpg"))
            oldPhone.db.foodEntryDao().upsert(entry("eday", "photos/2026/11/eday.jpg", day = "2026"))
            val oldBackup =
                BackupService(
                    ctx,
                    oldPhone.db,
                    oldPhone.clock,
                    oldPhone.dayClock,
                    settings("o.preferences_pb"),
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
            val newSettings = settings("n.preferences_pb")
            val newBackup =
                BackupService(ctx, newPhone.db, newPhone.clock, newPhone.dayClock, newSettings, testLocal()) {
                    error("no folder")
                }
            val restore =
                RestoreService(newPhone.db, newBackup, newSettings, { error("no folder") }, newPhone.clock, secrets)
            val factory = GitHubClientFactory { token, repo ->
                GitHubClient(OkHttpClient(), token, repo, baseUrl = server.url("/").toString())
            }
            val gh = GitHubRestore(factory, restore, newBackup, secrets)
            fake.externalCommit(DataRepoExporter.SNAPSHOT, oldBackup.exportJson())
            fake.externalCommit("photos/2026/11/ewrite.jpg", "PLANTED")

            val found = gh.scan("o/r", "t0k") as ScanResult.Found
            gh.restore(found.backup, RestoreMode.REPLACE, "o/r", "t0k") // a malformed day never throws here

            val dao = newPhone.db.foodEntryDao()
            assertThat(dao.get("eread")!!.photoPath).isNull() // the meal is kept, its bad path is not
            assertThat(dao.get("ewrite")!!.photoPath).isNull()
            assertThat(dao.get("eday")).isNotNull()
            assertThat(planted.exists()).isFalse()

            // Data from before this fix: the bad path is already in the database — the export never reads it.
            newPhone.db.foodEntryDao().upsert(entry("eread", "../f101-secret.jpg").copy(updatedAt = T + 5))
            newSettings.setSharePhotos(true)
            val exporter = DataRepoExporter(
                newPhone.db,
                FoodRepository(newPhone.db, newPhone.dayClock),
                newBackup,
                PhotoStore(ctx, newPhone.dayClock),
                newSettings,
                newPhone.dayClock,
                app.kalil.habits.CravingTimer(ctx, newPhone.dayClock),
            )
            val files = exporter.export(sinceMillis = null)
            assertThat(files.mapNotNull { it.bytes }.none { String(it) == "SECRET" }).isTrue()
            assertThat(PhotoStore(ctx, newPhone.dayClock).file("../f101-secret.jpg")).isNull()
            assertThat(PhotoStore(ctx, newPhone.dayClock).file("photos/2026/11/abc-1.jpg")).isNotNull()
            secret.delete()
        }

    private companion object {
        const val T = 1_762_495_200_000L // 2026-11-07 13:00 Bangkok
    }
}
