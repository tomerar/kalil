package app.kalil.closeday

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.add.ReviewPhase
import app.kalil.ui.add.ReviewProposalScreen
import app.kalil.ui.add.ReviewUiState
import app.kalil.ui.components.EntryBadge
import app.kalil.ui.components.EntryRow
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 008 T543 (FR-E22, A-14): the "needs details" review for PENDING and FAILED, and one badge. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F42PendingReviewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @org.junit.After fun dismiss() = compose.dismissOpenSheet()

    @Test
    fun `F42_G3 the needs-details review - manual entry and delete, Confirm off, never a spinner`() {
        var deleted = 0
        compose.setContent {
            KalilTheme {
                ReviewProposalScreen(
                    ReviewUiState(phase = ReviewPhase.NEEDS_DETAILS),
                    {},
                    { _, _ -> },
                    {},
                    {},
                    {},
                    {},
                    {},
                    onDelete = { deleted++ },
                )
            }
        }
        compose.onNodeWithText("This meal needs details", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Enter manually").assertIsDisplayed()
        compose.onNodeWithText("Confirm", substring = true).assertIsNotEnabled()
        compose.onAllNodesWithText("Analyzing", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Delete").performClick()
        assertThat(deleted).isEqualTo(1)
    }

    @Test
    fun `A-14 a photo whose file is gone shows a placeholder and no Claude button, the review still works`() {
        compose.setContent {
            KalilTheme {
                ReviewProposalScreen(
                    ReviewUiState(phase = ReviewPhase.NEEDS_DETAILS, photoPath = "photos/2026/11/gone.jpg"),
                    {},
                    { _, _ -> },
                    {},
                    {},
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithText("Photo not found").assertIsDisplayed()
        compose.onAllNodesWithText("Send this photo to Claude").assertCountEquals(0)
        compose.onNodeWithText("Enter manually").assertIsDisplayed()
    }

    @Test
    fun `F42_U1 the badge reads Needs details`() {
        compose.setContent { KalilTheme { EntryRow("Photo · 13:10", 0, 0, 0, 0, badge = EntryBadge.PENDING) } }
        compose.onNodeWithText("Needs details").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F42_U1 he - the badge reads ממתין לפרטים`() {
        compose.setContent { KalilTheme { EntryRow("תמונה · 13:10", 0, 0, 0, 0, badge = EntryBadge.PENDING) } }
        compose.onNodeWithText("ממתין לפרטים").assertIsDisplayed()
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals(n: Int) {
    assertThat(fetchSemanticsNodes().size).isEqualTo(n)
}
