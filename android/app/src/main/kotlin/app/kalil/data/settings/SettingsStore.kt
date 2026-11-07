package app.kalil.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Backup layers (plan.md §1). L1 is the database itself. */
enum class BackupLayer { FOLDER, AUTO_BACKUP, GITHUB }

/** Non-secret app settings (not domain data). Included in Auto Backup (L3). */
data class AppSettings(
    val onboardingDone: Boolean = false,
    val backupFolderUri: String? = null,
    val aiEnabled: Boolean = true,
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val trueBlack: Boolean = false,
    val includePhotosInFolderBackup: Boolean = true,
    val lastBackupAt: Map<BackupLayer, Long> = emptyMap(),
    val lastBackupError: String? = null,
) {
    companion object {
        /** Default Gemini Flash model; editable in Settings › AI because names change often (research D4). */
        const val DEFAULT_GEMINI_MODEL = "gemini-flash-latest"
    }
}

class SettingsStore(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<AppSettings> = dataStore.data.map { p ->
        AppSettings(
            onboardingDone = p[ONBOARDING_DONE] ?: false,
            backupFolderUri = p[BACKUP_FOLDER],
            aiEnabled = p[AI_ENABLED] ?: true,
            geminiModel = p[GEMINI_MODEL] ?: AppSettings.DEFAULT_GEMINI_MODEL,
            theme = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            trueBlack = p[TRUE_BLACK] ?: false,
            includePhotosInFolderBackup = p[FOLDER_PHOTOS] ?: true,
            lastBackupAt = BackupLayer.entries.mapNotNull { layer ->
                p[lastBackupKey(layer)]?.let { layer to it }
            }.toMap(),
            lastBackupError = p[LAST_BACKUP_ERROR],
        )
    }

    suspend fun current(): AppSettings = settings.first()

    /** Stable random id of this install (backup envelope `deviceId`). */
    suspend fun deviceId(): String {
        dataStore.data.first()[DEVICE_ID]?.let { return it }
        var id = ""
        dataStore.edit { p -> id = p[DEVICE_ID] ?: java.util.UUID.randomUUID().toString().also { p[DEVICE_ID] = it } }
        return id
    }

    suspend fun setOnboardingDone(done: Boolean) = dataStore.edit { it[ONBOARDING_DONE] = done }

    suspend fun setBackupFolder(uri: String?) = dataStore.edit {
        if (uri == null) it.remove(BACKUP_FOLDER) else it[BACKUP_FOLDER] = uri
    }

    suspend fun setAiEnabled(enabled: Boolean) = dataStore.edit { it[AI_ENABLED] = enabled }

    suspend fun setGeminiModel(model: String) = dataStore.edit { it[GEMINI_MODEL] = model.trim() }

    suspend fun setTheme(theme: ThemeMode) = dataStore.edit { it[THEME] = theme.name }

    suspend fun setTrueBlack(on: Boolean) = dataStore.edit { it[TRUE_BLACK] = on }

    suspend fun setIncludePhotos(on: Boolean) = dataStore.edit { it[FOLDER_PHOTOS] = on }

    suspend fun recordBackupSuccess(layer: BackupLayer, at: Long) = dataStore.edit {
        it[lastBackupKey(layer)] = at
        if (layer == BackupLayer.FOLDER) it.remove(LAST_BACKUP_ERROR)
    }

    suspend fun recordBackupError(message: String) = dataStore.edit { it[LAST_BACKUP_ERROR] = message }

    private fun lastBackupKey(layer: BackupLayer) = longPreferencesKey("last_backup_${layer.name.lowercase()}")

    companion object {
        const val DATASTORE_NAME = "settings"
        private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        private val DEVICE_ID = stringPreferencesKey("device_id")
        private val BACKUP_FOLDER = stringPreferencesKey("backup_folder_uri")
        private val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        private val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        private val THEME = stringPreferencesKey("theme")
        private val TRUE_BLACK = booleanPreferencesKey("true_black")
        private val FOLDER_PHOTOS = booleanPreferencesKey("folder_backup_photos")
        private val LAST_BACKUP_ERROR = stringPreferencesKey("last_backup_error")
    }
}
