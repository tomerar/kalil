package app.kalil.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `defaults, updates and backup bookkeeping`() = runTest {
        val file = tmp.newFile("settings.preferences_pb").also { it.delete() }
        val store = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })
        val defaults = store.current()
        assertThat(defaults.onboardingDone).isFalse()
        assertThat(defaults.aiEnabled).isTrue()
        assertThat(defaults.theme).isEqualTo(ThemeMode.SYSTEM)

        store.setBackupFolder("content://tree/x")
        store.setTheme(ThemeMode.DARK)
        store.recordBackupError("folder missing")
        store.recordBackupSuccess(BackupLayer.FOLDER, 123L)
        val s = store.current()
        assertThat(s.backupFolderUri).isEqualTo("content://tree/x")
        assertThat(s.theme).isEqualTo(ThemeMode.DARK)
        assertThat(s.lastBackupAt).containsExactly(BackupLayer.FOLDER, 123L)
        assertThat(s.lastBackupError).isNull()
    }
}
