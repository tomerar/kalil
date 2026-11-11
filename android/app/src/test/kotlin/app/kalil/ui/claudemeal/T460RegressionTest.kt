package app.kalil.ui.claudemeal

import android.content.ClipData
import android.content.ClipboardManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.claude.ClaudeMealParse
import app.kalil.core.claude.ClaudeMealParser
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * T460a (Goldfish #1, regression-first): the instructions Snap copies hold an example `kalil` block. On 1.4.0 the
 * clipboard banner offered that example and Paste imported it; the `KALIL-INSTRUCTIONS` marker stops both.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class T460RegressionTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val t = TestDb()
    private val clipboard = ctx.getSystemService(ClipboardManager::class.java)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    /** The generated asset (build time, from skills/kalil-meal/SKILL.md). */
    private val bundled = ctx.assets.open("kalil-instructions.txt").bufferedReader().use { it.readText() }

    @Test
    fun `T460a the generated asset is the reviewed golden file and starts with the marker`() {
        assertThat(bundled).isEqualTo(File("../buildSrc/src/test/resources/kalil-instructions.golden.txt").readText())
        assertThat(bundled.lineSequence().first()).matches("KALIL-INSTRUCTIONS v[0-9a-f]{8}")
    }

    @Test
    fun `T460a F29_B1 the bundled text parses as NoBlock although it holds the example block`() {
        assertThat(ClaudeMealParser.mayContain(bundled)).isTrue()
        assertThat(ClaudeMealParser.parse(bundled)).isEqualTo(ClaudeMealParse.NoBlock)
    }

    @Test
    fun `T460a F29_B1 banner check with the bundled text on the clipboard offers nothing`() {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)) {
                File(ctx.cacheDir, "t460-${System.nanoTime()}.preferences_pb")
            },
        )
        val vm = ClaudeClipboardViewModel(
            ctx,
            settings,
            ClaudeMealInbox(),
            t.dayClock,
            app.kalil.data.repo.FoodRepository(t.db, t.dayClock),
        )
        clipboard.setPrimaryClip(ClipData.newPlainText("Kalil", bundled))
        runBlocking { withContext(Dispatchers.Default) { withTimeout(5_000) { vm.check().join() } } }
        assertThat(vm.offer.value).isNull()
    }
}
