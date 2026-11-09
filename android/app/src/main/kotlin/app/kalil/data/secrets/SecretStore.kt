package app.kalil.data.secrets

import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.crypto.tink.Aead
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.GeneralSecurityException

/** Secrets the owner enters once. Never in git, never in any backup layer (research D8). */
enum class SecretKey(val prefName: String) {
    GITHUB_TOKEN("github_token"),
}

/**
 * Encrypted secret storage: values are AEAD-encrypted (Tink AES-256-GCM, key wrapped by the
 * Android Keystore — see SecretsModule) and stored as Base64 in a dedicated DataStore file
 * that is excluded from Auto Backup (res/xml/backup_rules.xml). The key name is the associated
 * data, so a ciphertext cannot be swapped between keys.
 */
class SecretStore(
    private val dataStore: DataStore<Preferences>,
    private val aead: Aead,
) {
    suspend fun get(key: SecretKey): String? {
        val stored = dataStore.data.first()[pref(key)] ?: return null
        return decrypt(key, stored)
    }

    /** SM-D-06: "set" means it decrypts — a key that can't be read after a reinstall shows as missing. */
    fun observeIsSet(key: SecretKey): Flow<Boolean> =
        dataStore.data.map { p -> p[pref(key)]?.let { decrypt(key, it) } != null }

    suspend fun set(key: SecretKey, value: String) {
        require(value.isNotBlank()) { "secret must not be blank" }
        val cipher = aead.encrypt(value.trim().toByteArray(Charsets.UTF_8), key.prefName.toByteArray())
        dataStore.edit { it[pref(key)] = Base64.encodeToString(cipher, Base64.NO_WRAP) }
    }

    suspend fun clear(key: SecretKey) {
        dataStore.edit { it.remove(pref(key)) }
    }

    /** Undecryptable (e.g. Keystore key lost after reinstall) → treated as "not set", never a crash. */
    private fun decrypt(key: SecretKey, stored: String): String? = try {
        val plain = aead.decrypt(Base64.decode(stored, Base64.NO_WRAP), key.prefName.toByteArray())
        String(plain, Charsets.UTF_8)
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /** D-52: the Google (Gemini) key isn't used any more — removed from the phone, not just hidden. */
    suspend fun forgetRetired() {
        dataStore.edit { p -> RETIRED.forEach { p.remove(stringPreferencesKey(it)) } }
    }

    private fun pref(key: SecretKey) = stringPreferencesKey(key.prefName)

    companion object {
        /** DataStore file name: files/datastore/secrets.preferences_pb (excluded from backups). */
        const val DATASTORE_NAME = "secrets"

        /** SharedPreferences file holding the Keystore-wrapped Tink keyset (excluded from backups). */
        const val KEYSET_PREFS = "kalil_secrets_keyset"
        const val KEYSET_NAME = "kalil_secrets"
        const val MASTER_KEY_URI = "android-keystore://kalil_secrets_master"

        /** Prefs of keys Kalil no longer uses (D-52: Gemini). */
        private val RETIRED = listOf("gemini_api_key")
    }
}
