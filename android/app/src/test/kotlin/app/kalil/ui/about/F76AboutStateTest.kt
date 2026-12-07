package app.kalil.ui.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 013 T650 F76 I1/R1 (FR-I01, FR-I02): „איך קליל מחשב“ keeps what he did — an open „למה?“ and his scroll survive a
 * rotation, and a page a link opened does not jump back to the linked section when its state is restored (Back to it,
 * or a rotation).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F76AboutStateTest {
    @get:Rule val compose = createComposeRule()

    private val intro = "Every number in the app comes from a known formula"

    private fun nodesIn(section: CalcSection) =
        compose.onAllNodes(hasAnyAncestor(hasTestTag(calcSectionTag(section))), true).fetchSemanticsNodes().size

    @Test
    fun `F76_I1 rotate on page 2 with a Why open - it stays open and the scroll stays`() {
        val tester = StateRestorationTester(compose)
        tester.setContent { KalilTheme { AboutScreen(AboutPage.CALC, CalcExplain.example()) } }
        // To the end of the page (the disclaimer), then open the last section's „למה?“.
        compose.onNodeWithTag("about_calc").performScrollToIndex(CalcSection.entries.size + 1)
        val closed = nodesIn(CalcSection.BMI)
        compose.onNodeWithTag("calc_bmi_why").performScrollTo().performClick()
        val open = nodesIn(CalcSection.BMI)
        assertThat(open).isGreaterThan(closed) // the why and its source
        compose.onNodeWithText(intro, substring = true).assertDoesNotExist() // scrolled past the intro

        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag(calcSectionTag(CalcSection.BMI)).assertIsDisplayed()
        assertThat(nodesIn(CalcSection.BMI)).isEqualTo(open)
        compose.onNodeWithText(intro, substring = true).assertDoesNotExist()
    }

    @Test
    fun `F76_R1 back on a page a link opened - his own scroll is kept, the link does not land again`() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            KalilTheme { AboutScreen(AboutPage.CALC, CalcExplain.example(), section = CalcSection.BMI) }
        }
        compose.onNodeWithTag(calcSectionTag(CalcSection.BMI)).assertIsDisplayed() // the link landed
        compose.onNodeWithTag("about_calc").performScrollToNode(hasTestTag("calc_calories"))
        compose.onNodeWithText(intro, substring = true).performScrollTo().assertIsDisplayed() // he scrolled to the top

        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(intro, substring = true).assertIsDisplayed()
        compose.onNodeWithTag(calcSectionTag(CalcSection.BMI)).assertDoesNotExist() // no second jump
    }
}
