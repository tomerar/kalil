package app.kalil.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComponentBehaviorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun captureFab_tapOpensCamera_longPressShowsMenu() {
        var camera = 0
        var favorite = 0
        compose.setContent {
            var expanded by remember { mutableStateOf(false) }
            KalilTheme {
                CaptureFab(expanded, {
                    expanded = it
                }, { camera++ }, listOf(CaptureAction(Icons.Rounded.Star, "Favorite") { favorite++ }))
            }
        }
        // 003 FR-E09: long-press = camera; one tap = every way to log, labelled.
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }
        assertThat(camera).isEqualTo(1)
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        compose.onNodeWithText("Favorite").assertExists()
        compose.onNodeWithText("Favorite").performTouchInput { click() }
        assertThat(favorite).isEqualTo(1)
        assertThat(camera).isEqualTo(1)
    }

    @Test
    fun entryRow_deleteAvailableToTalkBackAsCustomAction() {
        var deleted = false
        compose.setContent { KalilTheme { EntryRow("Toast", 120, 4, 20, 2, onDelete = { deleted = true }) } }
        val node = compose.onNodeWithText("Toast", useUnmergedTree = false)
        val actions = node.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
        actions.single { it.label == "Delete" }.action()
        assertThat(deleted).isTrue()
    }

    @Test
    fun proposal_nothingAppliedUntilAccept() {
        var accepted = false
        compose.setContent {
            KalilTheme {
                ProposalCard("Fix", listOf(DiffRow("Lunch", "640", "760")), "oil", {
                    accepted =
                        true
                }, {}, {})
            }
        }
        compose.onNodeWithText("Lunch").assertExists()
        assertThat(accepted).isFalse()
        compose.onNodeWithText("Accept").performSemanticsAction(SemanticsActions.OnClick)
        assertThat(accepted).isTrue()
    }

    @Test
    fun `T209 confirm morph - press commits, confirmed morphs then returns once`() {
        var clicks = 0
        var finished = 0
        var confirmed by mutableStateOf(false)
        compose.setContent {
            KalilTheme {
                ConfirmMorphButton("Save", confirmed, onClick = { clicks++ }, onFinished = { finished++ })
            }
        }
        compose.onNodeWithText("Save").performClick()
        assertThat(clicks).isEqualTo(1)
        confirmed = true // the save succeeded
        compose.waitUntil(5_000) { finished == 1 }
        compose.waitForIdle()
        assertThat(finished).isEqualTo(1)
    }

    @Test
    fun `F16_G1 FAB - tap opens the labelled sheet, TalkBack action Snap in Claude opens Claude`() {
        var camera = 0
        var expanded by mutableStateOf(false)
        compose.setContent {
            KalilTheme {
                KalilFabMenu(expanded, {
                    expanded = it
                }, { camera++ }, listOf(CaptureAction(Icons.Rounded.Star, "Favorite") {}))
            }
        }
        val node = compose.onNodeWithContentDescription("Log something").fetchSemanticsNode()
        val action = node.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].single()
        assertThat(action.label).isEqualTo("Snap in Claude")
        compose.runOnIdle { action.action() }
        assertThat(camera).isEqualTo(1)
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        compose.onNodeWithText("Favorite", useUnmergedTree = true).assertExists()
    }
}
