package app.kalil.ui.settings

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 006 T509 (FR-B11, A-22, D-66): Settings › מתקדם › About credits the bank's sources. */
@RunWith(AndroidJUnit4::class)
class T509CreditsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `T509 About credits the National Nutrition Database and USDA FoodData Central`() {
        compose.setContent { KalilTheme { DataCredits() } }
        compose.onNodeWithText("Food data").assertExists()
        compose.onNodeWithText("Israel's National Nutrition Database, Ministry of Health (data.gov.il)").assertExists()
        compose.onNodeWithText("USDA FoodData Central").assertExists()
    }

    @Test
    @Config(qualifiers = "iw")
    fun `T509 Hebrew - מאגר התזונה הלאומי, משרד הבריאות`() {
        compose.setContent { KalilTheme { DataCredits() } }
        compose.onNodeWithText("נתוני מזון").assertExists()
        compose.onNodeWithText("מאגר התזונה הלאומי, משרד הבריאות (data.gov.il)\u200F").assertExists()
    }
}
