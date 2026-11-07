package app.kalil.di

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import app.kalil.data.secrets.SecretStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SecretsModule {
    private const val TAG = "KalilSecrets"

    @Provides
    @Singleton
    fun aead(
        @ApplicationContext context: Context,
    ): Aead {
        AeadConfig.register()
        val handle = try {
            keysetHandle(context)
        } catch (e: GeneralSecurityException) {
            resetAndRetry(context, e)
        } catch (e: IOException) {
            resetAndRetry(context, e)
        }
        return handle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    /**
     * Keystore key missing or keyset unusable (e.g. data restored from elsewhere): secrets are
     * unrecoverable by design, so start a fresh keyset — the owner re-enters keys (research D8).
     * Never crash the app because of a secret.
     */
    private fun resetAndRetry(context: Context, cause: Exception): KeysetHandle {
        Log.w(TAG, "Secret keyset unusable, resetting secrets", cause)
        context.deleteSharedPreferences(SecretStore.KEYSET_PREFS)
        context.preferencesDataStoreFile(SecretStore.DATASTORE_NAME).delete()
        return keysetHandle(context)
    }

    private fun keysetHandle(context: Context): KeysetHandle = AndroidKeysetManager.Builder()
        .withSharedPref(context, SecretStore.KEYSET_NAME, SecretStore.KEYSET_PREFS)
        .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
        .withMasterKeyUri(SecretStore.MASTER_KEY_URI)
        .build()
        .keysetHandle

    @Provides
    @Singleton
    fun secretStore(
        @ApplicationContext context: Context,
        aead: Aead,
    ): SecretStore = SecretStore(
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile(SecretStore.DATASTORE_NAME) },
        aead,
    )
}
