package app.kalil.ui.add

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.style.TextDecoration
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.ui.components.PASTE_TAG
import app.kalil.ui.components.SNAP_TAG
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import app.kalil.core.food.MealTray as CoreTray

/**
 * 014 T674 (FR-V31, ux §3, A-9, A-37): Add drawn as a sheet — „מה אכלת?“ and ✕ „סיום“, the two way tiles
 * (Snap in Claude, Paste) with „הזן ידנית“ and „האוכל שלי“ one tap each, the scan icon in the field,
 * „צלם לאחר כך“ (BUG-089), the typed part underlined, an added row read „נוסף“ and the floating tray.
 * No logic change: T609 and the tap tests keep it.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T674AddSheetTest {
    @get:Rule val compose = createComposeRule()

    private val methods = mutableListOf<CaptureMethod>()
    private val snapped = mutableListOf<MealSlot?>()
    private var done = 0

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

    private fun show(
        state: AddFoodUiState = AddFoodUiState(slot = MealSlot.LUNCH),
        tray: TrayUi = TrayUi(),
        snapLater: Boolean = true,
    ) = compose.setContent {
        KalilTheme {
            AddFoodScreen(
                state,
                {},
                {},
                {},
                {},
                tray = tray,
                trayActions = TrayActions(onDone = { done++ }),
                onSnapLater = if (snapLater) ({ s -> snapped += s }) else null,
            ) { m, _ -> methods += m }
        }
    }

    @Test
    fun `A-37 BUG-089 Add has the Snap for later chip - one tap snaps for the meal`() {
        show()
        val chip = compose.onNode(hasContentDescription("Snap Lunch now, details later"))
        chip.performScrollTo().assert(hasText("Snap for later"))
        chip.performClick()
        assertThat(snapped).containsExactly(MealSlot.LUNCH)
        assertThat(methods).isEmpty()
    }

    @Test
    fun `A-37 another day's flow has no Snap for later`() {
        show(snapLater = false)
        compose.onAllNodesWithText("Snap for later").assertCountEquals(0)
    }

    @Test
    fun `A-9 two way tiles - Snap in Claude and Paste, then Manual entry, each one tap, no Barcode tile`() {
        show()
        compose.onNodeWithTag(SNAP_TAG).performScrollTo().assert(hasText("Snap in Claude")).performClick()
        compose.onNodeWithTag(PASTE_TAG).assert(hasContentDescription("Paste from Claude")).performClick()
        compose.onNodeWithTag("method-manual").performClick()
        assertThat(methods).containsExactly(CaptureMethod.CLAUDE, CaptureMethod.PASTE, CaptureMethod.MANUAL).inOrder()
        compose.onAllNodesWithText("Barcode").assertCountEquals(0)
        compose.onNode(hasContentDescription("Scan a barcode")).performClick()
        assertThat(methods.last()).isEqualTo(CaptureMethod.BARCODE)
        // The tiles sit side by side, at least 64 dp tall (ux §3).
        val snap = compose.onNodeWithTag(SNAP_TAG).getUnclippedBoundsInRoot()
        val paste = compose.onNodeWithTag(PASTE_TAG).getUnclippedBoundsInRoot()
        assertThat((snap.bottom - snap.top).value).isAtLeast(64f)
        assertThat(snap.top).isEqualTo(paste.top)
    }

    @Test
    fun `FR-V31 the sheet header - What did you eat as a heading, the X is Done`() {
        show()
        compose.onNode(hasText("What did you eat?") and isHeading()).assertExists()
        compose.onNode(hasContentDescription("Done")).performClick()
        assertThat(done).isEqualTo(1)
        // Drawn as a sheet: its top sits below the window's top (the scrim shows above it).
        assertThat(compose.onNodeWithTag(ADD_SHEET_TAG).getUnclippedBoundsInRoot().top.value).isAtLeast(70f)
    }

    @Test
    fun `FR-V31 the typed part of a result is underlined, the name reads whole`() {
        show(AddFoodUiState(query = "oat", slot = MealSlot.LUNCH, results = listOf(oat)))
        val node = compose.onNode(hasText("Oatmeal"), useUnmergedTree = true).performScrollTo().fetchSemanticsNode()
        val text = node.config[SemanticsProperties.Text].single()
        assertThat(text.text).isEqualTo("Oatmeal")
        val underline = text.spanStyles.single { it.item.textDecoration == TextDecoration.Underline }
        assertThat(underline.start to underline.end).isEqualTo(0 to 3)
    }

    @Test
    fun `FR-V31 an added row says Added, and the tray floats - inset from the edges, 64 dp, Done closes`() {
        val tray = TrayUi(
            items = listOf(CoreTray.Item("e1", "Oatmeal", 300.0)),
            summary = CoreTray.Summary(1, 300),
            times = mapOf("f1" to 1),
            slot = MealSlot.LUNCH,
        )
        show(AddFoodUiState(slot = MealSlot.LUNCH, mine = listOf(oat), favorites = listOf(oat)), tray)
        val added = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Added")
        compose.onNode(hasTestTag("pick-add-Oatmeal") and added).performScrollTo().assertExists()
        val bar = compose.onNodeWithTag(TRAY_TAG).getUnclippedBoundsInRoot()
        val root = compose.onNodeWithTag(ADD_SHEET_TAG).getUnclippedBoundsInRoot()
        assertThat((bar.left - root.left).value).isAtLeast(15.5f)
        assertThat((root.right - bar.right).value).isAtLeast(15.5f)
        assertThat((bar.bottom - bar.top).value).isAtLeast(64f)
        compose.onNode(hasText("Lunch: 1 added · 300 kcal")).assertExists()
        compose.onNode(hasText("Done")).performClick()
        assertThat(done).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `A-13 Hebrew two - the tray reads two items in words`() {
        val tray = TrayUi(
            items = listOf(CoreTray.Item("e1", "Oatmeal", 300.0), CoreTray.Item("e2", "Oatmeal", 300.0)),
            summary = CoreTray.Summary(2, 600),
            times = mapOf("f1" to 2),
            slot = MealSlot.LUNCH,
        )
        show(AddFoodUiState(slot = MealSlot.LUNCH), tray)
        compose.onNode(hasText("נוספו שני פריטים", substring = true)).assertExists()
    }
}
