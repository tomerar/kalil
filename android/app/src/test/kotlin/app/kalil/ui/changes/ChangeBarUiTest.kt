package app.kalil.ui.changes

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.BarAction
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.GroupMeta
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.MealSlot
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T605 (FR-H42, ux §6.2/§6.3, A-10): Today's delete offers its Undo in the change bar — no snackbar, no timeout —
 * then the effect verb „מחק שוב“; the bar is a polite live region with a pane title and a labelled ✕; at 200 % the
 * sentence wraps and is never cut.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChangeBarUiTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    @Test
    fun `F61_G1 T605 delete - the bar says what, Undo brings it back, Delete again removes it`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Food() }
        compose.eventually {
            compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, CHANGE_BAR_TAG))
                .fetchSemanticsNodes().isNotEmpty()
        } // the log itself is a change
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            compose.onNodeWithText("Delete").tap()
        }
        compose.eventually { rig.live().isEmpty() }
        compose.eventually { hasText("Deleted: Toast") }
        compose.mainClock.advanceTimeBy(NO_TIMEOUT_MS) // no timeout (ux §6.3)
        assertThat(hasText("Deleted: Toast")).isTrue()
        compose.onNodeWithText("Undo").assertExists().let { with(rig) { it.tap() } }
        compose.eventually { rig.live().size == 1 }
        compose.eventually { hasText("Back in Breakfast: Toast") }
        with(rig) { compose.onNodeWithText("Delete again").tap() }
        compose.eventually { rig.live().isEmpty() }
    }

    @Test
    fun `T605 TalkBack - a polite live region, a pane title and a labelled close`() {
        compose.setContent { KalilTheme { ChangeBar(sample, onAct = {}, onDismiss = {}) } }
        val bar = compose.onNodeWithTag(CHANGE_BAR_TAG).fetchSemanticsNode()
        assertThat(bar.config[SemanticsProperties.PaneTitle]).contains("Deleted")
        assertThat(
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNodes(),
        ).hasSize(1)
        compose.onNodeWithContentDescription("Close message").assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi", fontScale = 2f)
    fun `T605 at 200 percent in Hebrew the sentence wraps and is never cut`() {
        compose.setContent { KalilTheme { ChangeBar(sample, onAct = {}, onDismiss = {}, onOpenChanges = {}) } }
        val node = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertThat(layout.hasVisualOverflow).isFalse()
        assertThat(layout.isLineEllipsized(layout.lineCount - 1)).isFalse()
        assertThat(layout.getLineEnd(layout.lineCount - 1)).isEqualTo(layout.layoutInput.text.length) // nothing cut
    }

    /** The bar's sentence without its bidi isolates (names and amounts are wrapped in FSI…PDI). */
    private fun hasText(
        text: String,
    ) = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        .fetchSemanticsNodes().any { n ->
            n.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString()
                .filterNot { it in "\u2066\u2067\u2068\u2069" }.contains(text)
        }

    private val sample = BarUi(
        GroupMeta("g", 0, "2026-12-04", "2026-12-04", Area.FOOD, Kind.DELETE, Source.APP),
        ChangeSummary(
            area = Area.FOOD,
            kind = Kind.DELETE,
            names = listOf("Greek yogurt 3% with honey and granola"),
            kcal = 320,
            slot = MealSlot.SNACK,
        ),
        BarAction.Undo,
        count = 2,
    )
}

private const val NO_TIMEOUT_MS = 60_000L
