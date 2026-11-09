package app.kalil.data.secrets

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/** Uses a plain Tink AEAD (Robolectric has no Android Keystore); production wraps it with Keystore. */
@RunWith(AndroidJUnit4::class)
class SecretStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun aead(): Aead {
        AeadConfig.register()
        return KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun TestScope.store(file: File, aead: Aead) =
        SecretStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file }, aead) to file

    @Test
    fun `round trip and value is not stored in plaintext`() = runTest {
        val (store, file) = store(tmp.newFile("s.preferences_pb").also { it.delete() }, aead())
        assertThat(store.observeIsSet(SecretKey.GITHUB_TOKEN).first()).isFalse()
        store.set(SecretKey.GITHUB_TOKEN, "  ghp_secret-123 ")
        assertThat(store.get(SecretKey.GITHUB_TOKEN)).isEqualTo("ghp_secret-123")
        assertThat(store.observeIsSet(SecretKey.GITHUB_TOKEN).first()).isTrue()
        assertThat(file.readBytes().toString(Charsets.ISO_8859_1)).doesNotContain("ghp_secret-123")
        store.clear(SecretKey.GITHUB_TOKEN)
        assertThat(store.get(SecretKey.GITHUB_TOKEN)).isNull()
    }

    @Test
    fun `value from another key or a lost master key reads as not set instead of crashing`() = runTest {
        val file = tmp.newFile("s2.preferences_pb").also { it.delete() }
        val ds = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val writer = SecretStore(ds, aead())
        writer.set(SecretKey.GITHUB_TOKEN, "ghp_x")
        // Same file, different key (e.g. Keystore key gone after reinstall).
        val reader = SecretStore(ds, aead())
        assertThat(reader.get(SecretKey.GITHUB_TOKEN)).isNull()
        assertThat(writer.get(SecretKey.GITHUB_TOKEN)).isEqualTo("ghp_x")
    }

    @Test
    fun `F28_B6 SM-D-06 a key that can't be decrypted after a reinstall never shows as set`() = runTest {
        val file = tmp.newFile("s4.preferences_pb").also { it.delete() }
        val ds = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        SecretStore(ds, aead()).set(SecretKey.GITHUB_TOKEN, "ghp_x")
        val reinstalled = SecretStore(ds, aead()) // the Keystore key is gone
        assertThat(reinstalled.observeIsSet(SecretKey.GITHUB_TOKEN).first()).isFalse()
    }

    @Test
    fun `T354 the retired Google key is removed from the phone, the GitHub key stays`() = runTest {
        val file = tmp.newFile("s3.preferences_pb").also { it.delete() }
        val ds = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val store = SecretStore(ds, aead())
        store.set(SecretKey.GITHUB_TOKEN, "ghp_x")
        ds.edit { it[stringPreferencesKey("gemini_api_key")] = "encrypted-old-key" }
        store.forgetRetired()
        assertThat(ds.data.first()[stringPreferencesKey("gemini_api_key")]).isNull()
        assertThat(store.get(SecretKey.GITHUB_TOKEN)).isEqualTo("ghp_x")
    }
}
