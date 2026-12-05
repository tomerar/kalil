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
        store.setAppearance(AppearanceSettings(mode = ThemeMode.DARK.name))
        store.recordBackupError("folder missing")
        store.recordBackupSuccess(BackupLayer.FOLDER, 123L)
        val s = store.current()
        assertThat(s.backupFolderUri).isEqualTo("content://tree/x")
        assertThat(s.theme).isEqualTo(ThemeMode.DARK)
        assertThat(s.lastBackupAt).containsExactly(BackupLayer.FOLDER, 123L)
        assertThat(s.lastBackupError).isNull()
    }

    @Test
    fun `F02_E3 Claude limit and HC steps travel in backups - old backups leave them alone`() = runTest {
        fun store(name: String) = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile(name).also { it.delete() } },
        )
        val old = store("old.preferences_pb")
        old.setClaudeHourlyLimit(3)
        old.setHealthConnectSteps(true)
        val portable = old.portable()

        val fresh = store("new.preferences_pb")
        fresh.applyPortable(portable)
        assertThat(fresh.current().claudeHourlyLimit).isEqualTo(3)
        assertThat(fresh.current().healthConnectSteps).isTrue()

        // A backup written before T254 has neither field: the phone keeps what it has.
        fresh.setClaudeHourlyLimit(8)
        fresh.applyPortable(PortableSettings())
        assertThat(fresh.current().claudeHourlyLimit).isEqualTo(8)
        assertThat(fresh.current().healthConnectSteps).isTrue()
    }

    @Test
    fun `F02_E4 F14_B1 appearance - defaults, saved, travels in backups, older backups leave it alone`() = runTest {
        fun store(name: String) = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile(name).also { it.delete() } },
        )
        val a = store("a.preferences_pb")
        assertThat(a.appearance()).isEqualTo(AppearanceSettings())
        val chosen = AppearanceSettings(theme = "OCEAN", mode = "DARK", contrast = "HIGH", reduceMotion = true)
        a.setAppearance(chosen)
        assertThat(a.appearance()).isEqualTo(chosen)
        assertThat(a.current().theme).isEqualTo(ThemeMode.DARK) // one mode setting, shared with v1

        val b = store("b.preferences_pb")
        b.applyAppearance(a.appearance())
        assertThat(b.appearance()).isEqualTo(chosen)
        b.applyAppearance(AppearanceSettings(theme = "NOT_A_THEME", mode = "?", contrast = "?"))
        assertThat(b.appearance()).isEqualTo(AppearanceSettings(reduceMotion = false)) // unknown → defaults
    }
}
