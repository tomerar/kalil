package app.kalil.ui.add

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 007 F40 I1 (T529): a rotation while editing an item in the review keeps the editor and what he typed. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F40ReviewRotateTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F40_I1 rotate while editing in the review - the item edits are kept`() {
        val restore = StateRestorationTester(compose)
        var draft: ItemDraft? = null
        restore.setContent {
            KalilTheme { ItemEditFields(ReviewSamples.proposed.items.first(), null, {}) { draft = it } }
        }
        val kcal = compose.onNode(hasSetTextAction() and hasText("Calories"))
        kcal.performTextClearance()
        "275".forEach { kcal.performTextInput(it.toString()) } // one character at a time (1.0.1)
        restore.emulateSavedInstanceStateRestore()
        compose.onNode(hasSetTextAction() and hasText("275")).assertExists()
        compose.waitForIdle()
        org.junit.Assert.assertEquals(275.0, draft!!.item!!.kcal, 0.0)
        org.junit.Assert.assertEquals("Rice", draft!!.item!!.name)
    }
}
