package app.kalil.ui.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.KalilDatabase
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.SettingsSection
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
 * 009 T562 (FR-RX01…RX06, P13, SC-RX1): the switch in Settings › מתקדם, the first-time intro, the hub place only while
 * on, ⋮ › „כבה“ with Undo, and the two-step delete. Module-off regression first: the hub of a 1.7 user has no trace.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F46ModuleSwitchTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var module: ModuleState

    @Inject lateinit var repo: MedicationRepository

    @Before fun setUp() {
        hilt.inject()
        runBlocking { BackupSeed.seed(db) }
    }

    private fun waitText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 10_000)

    private fun waitTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 10_000)

    @Test
    fun `F46_B1 module off - the hub has no medication place (1_7 behaviour, SC-RX1)`() {
        compose.setContent { KalilTheme { SettingsScreen(onBack = {}) } }
        waitText("Advanced")
        compose.onNodeWithText("Medication support").assertDoesNotExist()
        compose.onNodeWithText("No medication yet").assertDoesNotExist()
    }

    @Test
    fun `F46_B1 a deep link to the module while off lands in Advanced with the switch off`() {
        compose.setContent { KalilTheme { SettingsScreen(onBack = {}, section = SettingsSection.MEDICATION) } }
        waitTag("med_switch")
        compose.onNodeWithTag("med_switch").assertIsOff()
        compose.onNodeWithText("Optional modules").assertIsDisplayed()
        compose.onNodeWithTag("med_intro").assertDoesNotExist()
    }

    @Test
    fun `F46_G1 turn on - 3 taps (hub, Advanced, switch), the intro once, then the empty state and the hub row`() {
        var back = 0
        compose.setContent { KalilTheme { SettingsScreen(onBack = { back++ }) } }
        waitText("Advanced")
        compose.onNodeWithText("Advanced").performScrollTo().performClick() // tap 2 (Settings = tap 1)
        waitTag("med_switch")
        compose.onNodeWithTag("med_switch").performClick() // tap 3
        waitTag("med_intro")
        compose.onNodeWithText(
            "Kalil helps you keep track — it never gives instructions about your medication. " +
                "Your doctor decides the dose and any change.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Got it").performClick()
        waitTag("med_empty")
        compose.onNodeWithText("Add medication").assertIsDisplayed()
        compose.onNodeWithText("Questions about the medication — ask your doctor or pharmacist").assertExists()
        runBlocking {
            assertThat(module.isOn()).isTrue()
            assertThat(repo.settings()!!.introSeenAt).isNotNull()
        }
        compose.onNodeWithText("Skip for now").performClick() // back to the hub, the module stays on
        waitText("No medication yet")
        compose.onNodeWithText("Medication support").assertIsDisplayed()
        assertThat(back).isEqualTo(0)
    }

    @Test
    fun `F46_M1 the hub shows the place while on, and off from the menu hides it with Undo`() {
        runBlocking {
            module.setEnabled(true)
            repo.markIntroSeen()
            repo.saveMedication(MedDraft("Example pill", MedForm.PILL, MedSchedule.DAILY, null, 480, "as prescribed"))
        }
        compose.setContent { KalilTheme { SettingsScreen(onBack = {}) } }
        waitText("Medication support")
        compose.onNodeWithText("1 medication").assertIsDisplayed()
        compose.onNodeWithText("Medication support").performClick()
        waitTag("med_menu")
        compose.onNodeWithTag("med_menu").performClick()
        compose.onNodeWithText("Turn off").performClick()
        waitText("Hidden — your data is kept")
        waitTag("med_switch")
        compose.onNodeWithTag("med_switch").assertIsOff()
        runBlocking {
            assertThat(module.isOn()).isFalse()
            assertThat(repo.medications()).hasSize(1)
        }
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(10_000) { runBlocking { module.isOn() } }
        runBlocking { assertThat(repo.medications()).hasSize(1) }
    }

    @Test
    fun `F46_E2 delete takes two confirms and turns the module off`() {
        runBlocking {
            module.setEnabled(true)
            repo.markIntroSeen()
            repo.saveMedication(MedDraft("Example pill", MedForm.PILL, MedSchedule.DAILY, null, 480, "as prescribed"))
        }
        compose.setContent { KalilTheme { SettingsScreen(onBack = {}, section = SettingsSection.MEDICATION) } }
        waitTag("med_menu")
        compose.onNodeWithTag("med_menu").performClick()
        compose.onNodeWithTag("med_menu_delete").performClick()
        compose.onNodeWithText(
            "Deleted from the phone and from future backups. Earlier backups and safety copies still contain them.",
        ).assertIsDisplayed()
        runBlocking { assertThat(repo.medications()).hasSize(1) } // nothing yet after the first step
        compose.onNodeWithTag("med_delete_next").performClick()
        compose.onNodeWithTag("med_delete_confirm").performClick()
        compose.waitUntil(10_000) { runBlocking { !module.isOn() } }
        runBlocking { assertThat(repo.medications()).isEmpty() }
    }
}
