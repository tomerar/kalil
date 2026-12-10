package app.kalil.ui.med

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kalil.MainActivity
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.settings.SettingsStore
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.ui.navigation.MedLinks
import app.kalil.ui.navigation.MedTarget
import app.kalil.ui.navigation.SettingsLinks
import app.kalil.ui.navigation.SettingsSection
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * 016 T729 (FR-MA03, A-11, A-12; SC-MA4, QA F92 G3): a tap on any module notification opens the area with the back
 * stack Today › More › area; another app's intent, or one with the module off, opens nothing. Invented names only.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F92NotificationTapTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var module: ModuleState

    @Inject lateinit var repo: MedicationRepository

    @get:Rule(order = 1)
    val onboarded = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking {
                settings.setOnboardingDone(true)
                module.setEnabled(true)
                repo.markIntroSeen()
                repo.saveMedication(
                    MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 10 * 60, "2.5 mg"),
                )
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private val area = hasText("Medication")

    private fun deliver(intent: (android.content.Context) -> Intent) {
        compose.activityRule.scenario.onActivity {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent(it))
        }
        compose.waitForIdle()
    }

    private fun back() {
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun selectedTab(name: String) = hasText(name) and isSelectable() and isSelected()

    private fun shows(m: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `F92_G3 SC-MA4 a dose notification - the area, back to More, back to Today`() {
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
        deliver { MedLinks.intent(it, MedTarget.AREA) }
        compose.waitUntilAtLeastOneExists(area, WAIT_MS)
        back()
        compose.waitUntil(WAIT_MS) { !shows(area) && shows(selectedTab("More")) }
        back()
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
    }

    @Test
    fun `F92_G3 A-11 a 1_9_6 medication-settings reminder opens the area too`() {
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
        deliver {
            app.kalil.diagnostics.InternalIntents.stamp(it, SettingsLinks.intent(it, SettingsSection.MEDICATION))
        }
        compose.waitUntilAtLeastOneExists(area, WAIT_MS)
        back()
        compose.waitUntil(WAIT_MS) { !shows(area) && shows(selectedTab("More")) }
    }

    /** 016 T734a/b (FR-MA03, FR-MA94): a task reminder opens Tools › tasks over the area; Back walks out. */
    @Test
    fun `F92_G3 T734a a task reminder - Tools over the area, back to the area, back to More`() {
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
        deliver { MedLinks.intent(it, MedTarget.TOOLS_TASKS) }
        compose.waitUntilAtLeastOneExists(hasText("Medical tasks"), WAIT_MS) // T734b: the task page itself
        back() // the task page → the Tools list
        // A Tools row is one TalkBack sentence (cleared semantics): found by its tag.
        val historyRow = hasTestTag(app.kalil.ui.med.area.toolsRowTag(app.kalil.ui.med.area.ToolsRow.HISTORY))
        compose.waitUntilAtLeastOneExists(historyRow, WAIT_MS)
        back()
        compose.waitUntil(WAIT_MS) { shows(area) && !shows(historyRow) }
        back()
        compose.waitUntil(WAIT_MS) { !shows(area) && shows(selectedTab("More")) }
    }

    @Test
    fun `FR-MA03 another app's open-med intent opens nothing`() {
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
        deliver {
            Intent(it, MainActivity::class.java).setAction(MedLinks.ACTION_OPEN_MED)
                .putExtra(MedLinks.EXTRA_MED_TARGET, MedTarget.AREA.name)
        }
        Thread.sleep(300)
        compose.waitForIdle()
        assertThat(shows(area)).isFalse()
        assertThat(shows(selectedTab("Today"))).isTrue()
    }

    @Test
    fun `FR-MA03 with the module off a stale intent lands on Today`() {
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
        runBlocking { module.setEnabled(false) }
        deliver { MedLinks.intent(it, MedTarget.AREA) }
        Thread.sleep(300)
        compose.waitForIdle()
        assertThat(shows(area)).isFalse()
        assertThat(shows(selectedTab("Today"))).isTrue()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
