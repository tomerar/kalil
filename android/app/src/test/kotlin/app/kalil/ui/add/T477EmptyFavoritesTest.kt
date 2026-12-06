package app.kalil.ui.add

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 005 T477 (US-P4, FR-P08, A-19, G-07): with no favorites the hub shows one short line and no heading; every capture
 * action stays (C-08); "no results" keeps its heading.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T477EmptyFavoritesTest {
    @get:Rule val compose = createComposeRule()

    private fun show(state: AddFoodUiState = AddFoodUiState()) =
        compose.setContent { KalilTheme { AddFoodScreen(state, {}, {}, {}, {}) { _, _ -> } } }

    private val oat = LibraryFoodEntity(
        "f1",
        0,
        0,
        null,
        "Oatmeal",
        kcalPerServing = 300.0,
        proteinG = 10.0,
        carbsG = 50.0,
        fatG = 6.0,
        favorite = true,
    )

    @Test
    fun `F32_B1 no favorites - one short line, no heading`() {
        show()
        compose.onNodeWithText("A meal you mark as a favorite shows up here").performScrollTo().assertExists()
        compose.onNode(hasText("Yours") and isHeading()).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F32_B1 Hebrew - one line, no heading`() {
        show()
        compose.onNodeWithText("ארוחה שתסמן כמועדפת תופיע כאן").performScrollTo().assertExists()
        compose.onNode(hasText("שלך") and isHeading()).assertDoesNotExist()
    }

    @Test
    fun `F32_M1 favorites present - the heading and the list (007 FR-M20 one list, Yours)`() {
        show(AddFoodUiState(favorites = listOf(oat), mine = listOf(oat)))
        compose.onNode(hasText("Yours") and isHeading()).performScrollTo().assertExists()
        compose.onNodeWithText("Oatmeal", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("A meal you mark as a favorite shows up here").assertDoesNotExist()
    }

    @Test
    fun `F32_G2 every capture action is still there (C-08)`() {
        show()
        listOf("Snap in Claude", "Manual entry", "My foods").forEach {
            compose.onNode(hasText(it)).performScrollTo().assertHasClickAction()
        }
        // 012 A-31 (FR-W61): the barcode is the search field's icon now (its method button went).
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Scan a barcode")).assertHasClickAction()
        // 007 T526: Paste is the split row's trailing part — read as "Paste from Claude"
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Paste from Claude")).performScrollTo()
            .assertHasClickAction()
    }

    @Test
    fun `F32_B1 no search results keep their heading (A-19)`() {
        show(AddFoodUiState(query = "zzz"))
        compose.onNode(hasText("Results") and isHeading()).performScrollTo().assertExists()
    }
}
