package app.kalil.qa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.ZoneProvider
import app.kalil.di.TimeModule
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * 014 T687 (QA F77 R1, F81 R1): a process death on a tab and in the chart's full view. The process death = every view
 * model gone (the activity's store cleared) and the app rebuilt from its saved state only. Fixed clock (Bangkok,
 * 2026-11-07 13:00, the seed's day), never the wall clock.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@UninstallModules(TimeModule::class)
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T687AppQaTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    private val bangkok = ZoneId.of("Asia/Bangkok")

    @BindValue @JvmField
    val clock: Clock = Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok)

    @BindValue @JvmField
    val zone: ZoneProvider = ZoneProvider { bangkok }

    @Inject lateinit var db: KalilDatabase

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            BackupSeed.seed(db)
            db.fastingConfigDao().clear()
        }
    }

    private val wait = 10_000L

    private fun tab(name: String) = hasText(name) and isSelectable()

    private fun processDeath(restore: StateRestorationTester) {
        compose.runOnIdle { compose.activity.viewModelStore.clear() }
        restore.emulateSavedInstanceStateRestore()
    }

    @Test
    fun `F77_R1 process death on Progress - the app returns to Progress with the nav visible`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        compose.waitUntilAtLeastOneExists(tab("Progress"), wait)
        compose.onNode(tab("Progress")).performClick()
        compose.waitUntil(wait) { runCatching { compose.onNode(tab("Progress")).assertIsSelected() }.isSuccess }
        processDeath(restore)
        compose.waitUntilAtLeastOneExists(tab("Progress"), wait)
        compose.onNode(tab("Progress")).assertIsSelected()
        listOf("Today", "Food", "More").forEach { compose.onNode(tab(it)).assertExists() }
    }

    @Test
    fun `F81_R1 process death in the full view - the same topic and range`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        compose.waitUntilAtLeastOneExists(tab("Progress"), wait)
        compose.onNode(tab("Progress")).performClick()
        val open = hasContentDescription("Open the chart full screen")
        compose.waitUntilAtLeastOneExists(open, wait)
        compose.onNode(open).performClick()
        val week = hasText("Week") and isSelectable()
        compose.waitUntilAtLeastOneExists(week, wait)
        compose.onAllNodes(week).onFirst().performClick()
        compose.waitUntil(wait) { runCatching { compose.onAllNodes(week).onFirst().assertIsSelected() }.isSuccess }
        // Process death keeps only saved state: the range lives in it (rememberSaveable in the nav entry). Clearing
        // the ViewModelStore here would run NavHost's onCleared, which drops the entry's saved state — Android never
        // calls onCleared at process death, so this case restores the saved state alone (the data reloads from Room).
        restore.emulateSavedInstanceStateRestore()
        compose.waitUntilAtLeastOneExists(week, wait)
        compose.onAllNodes(week).onFirst().assertIsSelected()
        compose.onAllNodes(hasText("Weight")).onFirst().assertExists() // the topic: Progress opens on Weight (A-7)
        compose.onAllNodes(open).assertCountEquals(0) // still in the full view, not back on Progress
    }
}
