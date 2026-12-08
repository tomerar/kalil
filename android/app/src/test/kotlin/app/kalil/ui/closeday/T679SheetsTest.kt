package app.kalil.ui.closeday

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayKind
import app.kalil.core.day.DayReading
import app.kalil.core.day.Size
import app.kalil.core.day.SizeChip
import app.kalil.core.model.MealSlot
import app.kalil.day.CloseDayData
import app.kalil.day.OpenMeal
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * 014 T679 (FR-V30, FR-V32, ux §11; F83_G2, F83_B1): every sheet is a [KalilSheet] (32 corner, handle, 45 % scrim);
 * the close-day sheet keeps every 008 option, shows no calorie total when all is logged, the answered meals with a ✓,
 * „הכל רשום“, and „היום נסגר ✓“ for 900 ms before it goes.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T679SheetsTest {
    @get:Rule val compose = createComposeRule()

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun day(open: List<MealSlot>, skipped: Set<MealSlot> = emptySet(), hasEntries: Boolean = true) =
        CloseDayData(
            day = "2026-11-07",
            today = true,
            yesterday = false,
            reading = DayReading(DayKind.OPEN, null, open, skipped, emptyList()),
            open = open.map {
                OpenMeal(
                    it,
                    listOf(SizeChip(Size.LIGHT, 380), SizeChip(Size.REGULAR, 560), SizeChip(Size.BIG, 780)),
                    null,
                )
            },
            pending = emptyList(),
            hasEntries = hasEntries,
            windowSlots = linkedSetOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER),
        )

    @Test
    fun `FR-V30 no sheet is drawn without KalilSheet - one shape, handle and scrim for all`() {
        val main = File("src/main/kotlin")
        val raw = main.walkTopDown().filter { it.extension == "kt" && it.name != "KalilSheet.kt" }
            .filter {
                Regex("""(?<![\w.])ModalBottomSheet\(|material3\.ModalBottomSheet\(""").containsMatchIn(it.readText())
            }
            .map { it.path }.toList()
        assertThat(raw).isEmpty()
        val sheet = File(main, "app/kalil/ui/components/KalilSheet.kt").readText()
        assertThat(sheet).contains("shape = SheetShape")
        assertThat(sheet).contains("BottomSheetDefaults.DragHandle()")
        assertThat(sheet).contains("SHEET_SCRIM_ALPHA = 0.45f")
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun `FR-V30 a sheet shows its grab handle`() {
        compose.setContent { KalilTheme { KalilSheet(onDismissRequest = {}) { Text("Inside") } } }
        compose.onNodeWithText("Inside").assertExists()
        compose.onNode(hasContentDescription("Drag handle", substring = true, ignoreCase = true)).assertExists()
    }

    @Test
    fun `F83_G2 ux 11 all logged - All logged, answered meals ticked, no calorie text, the name kept`() {
        compose.setContent {
            KalilTheme {
                CloseDayContent(day(open = emptyList(), skipped = setOf(MealSlot.SNACK)), false, CloseDayActions())
            }
        }
        compose.onNode(hasText("All logged") and heading).assertExists()
        compose.onNode(hasText("Close the day") and heading).assertExists()
        listOf("Breakfast", "Lunch", "Dinner", "Snack · You didn't eat").forEach {
            compose.onNodeWithText(it).performScrollTo().assertExists()
        }
        // SC-B3: no number on the sheet at all — no total, no kcal.
        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .flatMap { n -> n.config[SemanticsProperties.Text].map { it.text } }
        assertThat(texts.filter { t -> t.any(Char::isDigit) }).isEmpty()
        compose.onNode(hasText("Close the day") and hasClickAction()).assertExists()
    }

    @Test
    fun `F83_G2 F83_B1 open meals - every 008 option and Cancel kept, no tick for an open meal`() {
        compose.setContent {
            KalilTheme {
                Column {
                    CloseDayContent(day(open = listOf(MealSlot.DINNER), hasEntries = false), true, CloseDayActions())
                }
            }
        }
        compose.onNode(hasText("Close the day") and heading).assertExists()
        compose.onNode(hasText("All logged")).assertDoesNotExist()
        listOf("I didn't eat", "Close as partial", "Yes, I didn't eat", "Cancel").forEach {
            compose.onNode(hasText(it) and hasClickAction()).performScrollTo().assertExists()
        }
        compose.onNode(hasContentDescription("Regular meal, 560 calories, log")).assertExists()
        compose.onNodeWithText("Breakfast").assertExists() // answered → its ✓ row
        compose.onNode(hasText("Dinner") and !heading).assertDoesNotExist() // open → its chips, not a ✓
    }

    @Test
    fun `FR-V32 closed - the button reads Day closed for 900 ms, then the sheet goes, one CONFIRM path`() {
        val closed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var dismissed = 0
        var done = false
        compose.mainClock.autoAdvance = false
        compose.setContent {
            KalilTheme {
                CloseDayClosedHaptic(closed, onDismiss = { dismissed++ }, onClosed = { done = true })
            }
        }
        compose.mainClock.advanceTimeBy(100)
        compose.runOnIdle { closed.tryEmit(Unit) }
        compose.mainClock.advanceTimeBy(100)
        assertThat(done).isTrue()
        assertThat(dismissed).isEqualTo(0)
        compose.mainClock.advanceTimeBy(CLOSE_HOLD_MILLIS)
        compose.waitForIdle()
        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun `FR-V32 the done footer - Day closed tick instead of the button, in both languages`() {
        compose.setContent {
            KalilTheme { CloseDayContent(day(open = emptyList()), false, CloseDayActions(), done = true) }
        }
        compose.onNode(hasText("Day closed ✓") and hasClickAction()).performScrollTo().assertExists()
        compose.onNode(hasText("Close the day") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `Hebrew 200 percent - the words of ux 11`() {
        compose.setContent {
            KalilTheme { CloseDayContent(day(open = emptyList()), false, CloseDayActions()) }
        }
        compose.onNode(hasText("הכל רשום") and heading).assertExists()
        compose.onNode(hasText("לסגור את היום") and hasClickAction()).performScrollTo().assertExists()
    }
}
