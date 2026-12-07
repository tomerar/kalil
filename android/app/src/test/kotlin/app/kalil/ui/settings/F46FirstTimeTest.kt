package app.kalil.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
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
 * 009 T574 (F46 I1, U1; P13): the first time with the module — the switch row read as one stop with its line at 200 %,
 * the intro with one button, the intro still owed after a process death right after the switch, What's new silent
 * about the module while it is off.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F46FirstTimeTest {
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

    private fun open() =
        compose.setContent { KalilTheme { SettingsScreen(onBack = {}, section = SettingsSection.MEDICATION) } }

    @Test
    @Config(fontScale = 2f)
    fun `F46_U1 the switch row is one stop with its line, 200 percent wraps, the intro has one button`() {
        open()
        compose.waitUntilAtLeastOneExists(hasTestTag("med_switch"), 10_000)
        val row = compose.onNodeWithTag("med_switch").fetchSemanticsNode()
        val texts = row.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }
        assertThat(texts).containsExactly(
            "Medication support",
            "For people on a prescribed weight-loss medication — off",
        ).inOrder()
        assertThat(row.config[SemanticsProperties.Role]).isEqualTo(Role.Switch)
        assertThat(row.boundsInRoot.right).isAtMost(compose.onRoot().fetchSemanticsNode().boundsInRoot.right)
        compose.onNodeWithTag("med_switch").performClickSafe()
        compose.waitUntilAtLeastOneExists(hasTestTag("med_intro"), 10_000)
        val buttons = compose.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and
                hasAnyAncestor(hasTestTag("med_intro")),
        ).fetchSemanticsNodes()
        assertThat(buttons).hasSize(1)
    }

    @Test
    fun `F46_I1 on, then the process dies before the intro - still on, the intro shows on the next open`() {
        runBlocking { module.setEnabled(true) } // the switch's write committed; the process died before the intro
        open()
        compose.waitUntilAtLeastOneExists(hasTestTag("med_intro"), 10_000)
        assertThat(runBlocking { module.isOn() }).isTrue()
        assertThat(runBlocking { repo.settings()!!.introSeenAt }).isNull()
        compose.onNodeWithText("Got it").performClickSafe()
        compose.waitUntilAtLeastOneExists(hasTestTag("med_empty"), 10_000)
        assertThat(runBlocking { repo.settings()!!.introSeenAt }).isNotNull()
    }

    @Test
    fun `F46_U1 What's new says nothing about the module while it is off`() {
        compose.setContent { KalilTheme { AboutSection() } }
        compose.waitUntilAtLeastOneExists(hasText("What's new"), 10_000)
        compose.onNodeWithText("What's new").performClickSafe()
        // 013 FR-B09 (T649): the notes describe 1.9.3 now.
        compose.waitUntilAtLeastOneExists(hasText("Kalil has a new face", substring = true), 10_000)
        compose.onNodeWithText("Medication support", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Summary for your visit", substring = true).assertDoesNotExist()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performClickSafe() =
        performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
}
