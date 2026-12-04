package app.kalil.ui.areas

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.med.ModuleState
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * 011 T610 (P13, D-80): with the module off the medication area does not exist (it leaves at once and shows
 * nothing); with it on, it is the 009 place with 🕒 „שינויים“.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T610AreasHiltTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var module: ModuleState

    @Before fun setUp() {
        hilt.inject()
        runBlocking { BackupSeed.seed(db) }
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    @Test
    fun `F64_B1 P13 module off - the medication area shows nothing and leaves at once`() {
        var back = 0
        compose.setContent { KalilTheme { MedAreaRoute(onBack = { back++ }, onOpenChanges = {}) } }
        until { back == 1 }
        compose.onNode(hasText("My medication")).assertDoesNotExist()
        compose.onNode(hasTestTag("med_screen")).assertDoesNotExist()
    }

    @Test
    fun `F64_G3 module on - the medication area shows the 009 place with Changes`() {
        runBlocking { module.setEnabled(true) }
        var back = 0
        compose.setContent { KalilTheme { MedAreaRoute(onBack = { back++ }, onOpenChanges = {}) } }
        compose.waitUntilAtLeastOneExists(hasText("My medication"), 10_000)
        compose.onNode(hasContentDescription("Changes")).assertExists()
        assertThat(back).isEqualTo(0)
    }
}
