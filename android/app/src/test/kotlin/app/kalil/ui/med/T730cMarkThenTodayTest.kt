package app.kalil.ui.med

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
import app.kalil.ui.changes.CHANGE_BAR_TAG
import app.kalil.ui.navigation.MedLinks
import app.kalil.ui.navigation.MedTarget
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
 * 016 T730c (A-1, SC-MA1; QA F91 E1): a medication change made today shows in the change bar inside the area only —
 * on Today and on More there is no bar for it and no medication text anywhere in the tree. Invented names only.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T730cMarkThenTodayTest {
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
                // A journaled change of today, made in the app (the medication's add).
                repo.saveMedication(
                    MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 10 * 60, "2.5 mg"),
                )
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun shows(m: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private val bar = hasTestTag(CHANGE_BAR_TAG)
    private val name = hasText("Example injection", substring = true)

    private fun selectedTab(tab: String) = hasText(tab) and isSelectable() and isSelected()

    private fun back() {
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `A-1 SC-MA1 the bar in the area, none on More or Today, and no medication text there`() {
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
        Thread.sleep(SETTLE_MS)
        compose.waitForIdle()
        assertThat(shows(bar)).isFalse()
        assertThat(shows(name)).isFalse()
        compose.activityRule.scenario.onActivity {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(
                it,
                MedLinks.intent(it, MedTarget.AREA),
            )
        }
        // Inside the area the bar carries the change.
        compose.waitUntil(WAIT_MS) { shows(bar) }
        back()
        compose.waitUntilAtLeastOneExists(selectedTab("More"), WAIT_MS)
        compose.waitUntil(WAIT_MS) { !shows(bar) }
        back()
        compose.waitUntilAtLeastOneExists(selectedTab("Today"), WAIT_MS)
        Thread.sleep(SETTLE_MS)
        compose.waitForIdle()
        assertThat(shows(bar)).isFalse()
        assertThat(shows(name)).isFalse()
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val SETTLE_MS = 300L
    }
}
