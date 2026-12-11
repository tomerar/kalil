package app.kalil.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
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
 * 009 T562 (FR-RX01…RX06, P13, SC-RX1): the switch in Settings › מתקדם, the first-time intro, the hub row only while
 * on, ⋮ › „כבה“ with Undo, and the two-step delete. Module-off regression first: the hub of a 1.7 user has no trace.
 * 016 T734d: the Settings place is gone — the row, the switch and old links open the area (FR-MA04), whose ⋮ holds
 * off and delete (FR-MA12).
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

    /** Settings and the area as the nav graph joins them (016 FR-MA04: the hub row, the switch, an old link). */
    private var inArea by androidx.compose.runtime.mutableStateOf(false)

    private fun host(section: SettingsSection? = null) = compose.setContent {
        // Each screen keeps its saved state while the other is shown, as a back-stack entry does.
        val saved = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        KalilTheme {
            if (inArea) {
                saved.SaveableStateProvider("area") {
                    app.kalil.ui.med.area.MedAreaHost(onBack = { inArea = false }, onOpenChanges = {})
                }
            } else {
                saved.SaveableStateProvider("settings") {
                    SettingsScreen(onBack = {}, section = section, onOpenMedication = { inArea = true })
                }
            }
        }
    }

    private fun medication() = runBlocking {
        module.setEnabled(true)
        repo.markIntroSeen()
        repo.saveMedication(MedDraft("Example pill", MedForm.PILL, MedSchedule.DAILY, null, 480, "as prescribed"))
    }

    @Test
    fun `F46_G1 turn on - 3 taps (hub, Advanced, switch), the area opens on its intro, then the form (FR-MA04)`() {
        host()
        waitText("Advanced")
        compose.onNodeWithText("Advanced").performScrollTo().performClick() // tap 2 (Settings = tap 1)
        waitTag("med_switch")
        compose.onNodeWithTag("med_switch").performClick() // tap 3
        waitTag("med_intro")
        assertThat(inArea).isTrue()
        compose.onNodeWithText(
            "Kalil helps you keep track — it never gives instructions about your medication. " +
                "Your doctor decides the dose and any change.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Got it").performClick()
        waitTag(app.kalil.ui.med.area.MED_FORM_TAG) // nothing yet: the form follows the intro
        runBlocking {
            assertThat(module.isOn()).isTrue()
            assertThat(repo.settings()!!.introSeenAt).isNotNull()
        }
        inArea = false // back in Settings: the module stays on, the hub has its row
        waitTag("med_switch")
        compose.onNodeWithTag("med_switch").assertIsOn()
    }

    @Test
    fun `F46_R3 the hub row opens the area while on, and off from the area's menu hides it with Undo`() {
        medication()
        host()
        waitText("Medication support")
        compose.onNodeWithText("1 medication").assertIsDisplayed()
        compose.onNodeWithText("Medication support").performClick()
        waitTag("med_menu")
        assertThat(inArea).isTrue()
        compose.onNodeWithTag("med_menu").performClick()
        compose.onNodeWithTag("med_menu_off").performClick()
        waitText("Hidden — your data is kept")
        compose.waitUntil(10_000) { runBlocking { !module.isOn() } }
        runBlocking { assertThat(repo.medications()).hasSize(1) }
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(10_000) { runBlocking { module.isOn() } }
        runBlocking { assertThat(repo.medications()).hasSize(1) }
        assertThat(inArea).isTrue() // Undo keeps him in the area
    }

    @Test
    fun `F46_R3 an old link to the medication place while on opens the area`() {
        medication()
        host(SettingsSection.MEDICATION)
        compose.waitUntil(10_000) { inArea }
        waitTag("med_menu")
    }

    @Test
    fun `F46_B2 delete from the area's menu takes two confirms, turns the module off and leaves the area`() {
        medication()
        host(SettingsSection.MEDICATION)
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
        // The area closes once the data is gone (Room resumes on the main looper: let it run while waiting).
        compose.waitUntil(10_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            !inArea
        }
        compose.waitForIdle()
        assertThat(inArea).isFalse() // the old link is not followed again
    }
}
