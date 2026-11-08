package app.kalil.qa

import android.content.Context
import android.provider.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.backup.BackupService
import app.kalil.backup.FileBackupFolder
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.data.TestDb
import app.kalil.data.settings.AppearanceSettings
import app.kalil.ui.settings.AppearanceSection
import app.kalil.ui.settings.AppearanceViewModel
import app.kalil.ui.theme.KalilContrast
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.KalilThemeName
import app.kalil.ui.theme.KalilThemeSpec
import app.kalil.ui.theme.LocalReduceMotion
import app.kalil.ui.theme.rememberReduceMotion
import app.kalil.ui.theme.resolveContrast
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** F14 (002 US-D1/US-D2): themes, contrast, reduce motion — the cases not covered by unit tests. */
@RunWith(AndroidJUnit4::class)
class F14ThemesFlowTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `F14_M1 theme changes while a sheet is open - the sheet re-themes and keeps its input`() {
        var theme by mutableStateOf(KalilThemeName.KALIL)
        var sheetColor = Color.Unspecified
        compose.setContent {
            KalilTheme(theme = theme) {
                ModalBottomSheet(onDismissRequest = {}) {
                    var text by rememberSaveable { mutableStateOf("") }
                    sheetColor = MaterialTheme.colorScheme.primary
                    TextField(text, { text = it }, label = { Text("Note") })
                }
            }
        }
        compose.onNodeWithText("Note").performTextInput("half a portion")
        theme = KalilThemeName.SUNSET
        compose.waitForIdle()
        compose.onNodeWithText("half a portion").assertExists()
        assertThat(sheetColor).isEqualTo(KalilThemeSpec(KalilThemeName.SUNSET).colorScheme().primary)
    }

    @Test // default SDK 36 (≥ 34: the phone's contrast setting exists)
    fun `F14_E1 in-app contrast wins over the phone - System follows the phone`() {
        org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.UiModeManager::class.java)).setContrast(1f)
        assertThat(resolveContrast("STANDARD", ctx)).isEqualTo(KalilContrast.STANDARD)
        assertThat(resolveContrast("SYSTEM", ctx)).isEqualTo(KalilContrast.HIGH)
        assertThat(resolveContrast("not-a-value", ctx)).isEqualTo(KalilContrast.HIGH)
    }

    @Test
    fun `F14_E2 animator scale 0 or the in-app switch both mean reduce motion`() {
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var system = false
        var inApp = false
        compose.setContent {
            system = rememberReduceMotion()
            androidx.compose.runtime.CompositionLocalProvider(LocalReduceMotion provides true) {
                inApp = rememberReduceMotion()
            }
        }
        compose.waitForIdle()
        assertThat(system).isTrue()
        assertThat(inApp).isTrue()
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @Test
    fun `F14_I1 the theme is saved before the reveal plays - process death mid-reveal keeps it`() {
        val io = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
        val settings = app.kalil.data.settings.SettingsStore(
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = io) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        // A reveal that never ends = the process dies mid-animation.
        val endless = object : app.kalil.ui.theme.ThemeRevealState() {
            override suspend fun play(
                from: androidx.compose.ui.geometry.Offset,
                newBackground: Color,
                reduced: Boolean,
                apply: suspend () -> Unit,
            ) = kotlinx.coroutines.awaitCancellation()
        }
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(app.kalil.ui.theme.LocalThemeReveal provides endless) {
                KalilTheme { AppearanceSection(AppearanceViewModel(settings)) }
            }
        }
        compose.onNodeWithText("Ocean").performClick()
        val deadline = System.currentTimeMillis() + 5_000
        while (runBlocking { settings.appearance().theme } != "OCEAN" && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
        }
        assertThat(runBlocking { settings.appearance().theme }).isEqualTo("OCEAN")
        io.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    @Test
    fun `F14_R1 restoring a backup restores the appearance`() = runTest {
        val old = TestDb()
        val phone = TestDb()
        BackupSeed.seed(old.db)
        val chosen = AppearanceSettings(theme = "FOREST", mode = "DARK", contrast = "MEDIUM", reduceMotion = true)
        val json = BackupSerializer(old.db, old.clock, "0.8.0", "old", appearance = { chosen }).export()
        val settings = app.kalil.data.settings.SettingsStore(
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("p.preferences_pb").also { it.delete() }
            },
        )
        val folder = tmp.newFolder()
        val backup = BackupService(ctx, phone.db, phone.clock, phone.dayClock, settings) { FileBackupFolder(folder) }
        val restore = RestoreService(phone.db, backup, settings, { FileBackupFolder(folder) }, phone.clock)
        restore.restore(restore.parseFile(json), RestoreMode.REPLACE)
        assertThat(settings.appearance()).isEqualTo(chosen)
        old.close()
        phone.close()
    }
}
