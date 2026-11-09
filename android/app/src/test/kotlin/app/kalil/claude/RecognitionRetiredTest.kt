package app.kalil.claude

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.secrets.SecretStore
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 003 T354 (D-52): what ≤ 1.2 left behind for in-app recognition is cleaned up — without losing a meal. */
@RunWith(AndroidJUnit4::class)
class RecognitionRetiredTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)

    @After fun close() = t.close()

    @Test
    fun `F05_R1 a waiting photo becomes enter-manually with its photo, the Google key goes, the rest stays`() = runTest {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            ctx,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        AeadConfig.register()
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val ds = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(ctx.cacheDir, "retired-${System.nanoTime()}.preferences_pb")
        }
        val secrets = SecretStore(ds, aead)
        ds.edit { it[stringPreferencesKey("gemini_api_key")] = "old" }
        val waiting = food.log(FoodSource.PHOTO, emptyList(), photoPath = "photos/a.jpg", aiStatus = AiStatus.PENDING)
        val done = food.log(FoodSource.MANUAL, emptyList(), aiStatus = AiStatus.CONFIRMED)

        val retired = RecognitionRetired(ctx, food, secrets)
        retired.run()
        retired.run() // every start: idempotent

        val w = food.get(waiting)!!.entry
        assertThat(w.aiStatus).isEqualTo(AiStatus.FAILED) // "enter manually"
        assertThat(w.photoPath).isEqualTo("photos/a.jpg")
        assertThat(w.deletedAt).isNull()
        assertThat(food.get(done)!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(food.pending()).isEmpty()
        assertThat(ds.data.first()[stringPreferencesKey("gemini_api_key")]).isNull()
    }
}
