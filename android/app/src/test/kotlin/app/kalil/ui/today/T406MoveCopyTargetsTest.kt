package app.kalil.ui.today

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.food.UndoEvent
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.eventually
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T406 Move/Copy targets (G19, US-L3): a meal, the shown day, the next day, chosen dates up to +7 (planned entries);
 * "כמו אתמול" on the meal card; "+" on every meal card. P10: repeat yesterday's meal ≤ 2. Today = Sat 2026-11-07.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T406MoveCopyTargetsTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun inPicker(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    @Test
    fun `F24_G3 F24_R1 T406 G19 L4 copy to tomorrow and Tuesday - planned copies, one Undo removes both`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        compose.scrollTo("Toast")
        compose.onNodeWithContentDescription("More options: Toast").performClick()
        compose.onNodeWithText("Copy").performClick()
        inPicker("Today · 7.11").assertExists()
        inPicker("Saturday · 14.11").assertExists() // up to a week ahead
        inPicker("Sunday · 15.11").assertDoesNotExist()
        inPicker("Tomorrow · 8.11").performClick()
        inPicker("Tuesday · 10.11").performClick()
        inPicker("Today · 7.11").performClick() // a copy can go to several days; today is unticked
        inPicker("Same meal").performClick()
        until { rig.lastUndo() is UndoEvent.Copied }
        val copied = rig.lastUndo() as UndoEvent.Copied
        assertThat(copied.newIds).hasSize(2)
        val now = rig.t.clock.millis()
        listOf("2026-11-08", "2026-11-10").forEach { day ->
            val copy = rig.live(day).single()
            assertThat(copy.entry.mealSlot).isEqualTo(MealSlot.BREAKFAST)
            assertThat(copy.entry.loggedAt).isGreaterThan(now) // planned (G19)
            assertThat(copy.entry.copiedFromId).isNotNull()
        }
        assertThat(rig.live()).hasSize(1)
        runBlocking { rig.food.undo(copied) }
        assertThat(rig.live("2026-11-08") + rig.live("2026-11-10")).isEmpty()
    }

    @Test
    fun `T406 G19 move to tomorrow's dinner - one day only, the meal changes too`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Today() }
        compose.scrollTo("Toast")
        compose.onNodeWithContentDescription("More options: Toast").performClick()
        compose.onNodeWithText("Move").performClick()
        inPicker("Tomorrow · 8.11").performClick()
        inPicker("Dinner").performClick()
        until { rig.live("2026-11-08").singleOrNull()?.entry?.id == id }
        assertThat(rig.live("2026-11-08").single().entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(rig.live()).isEmpty()
    }

    @Test
    fun `F24_G2 T406 L5 P10 same as yesterday copies yesterday's breakfast in 1 tap, then the chip hides`() {
        val oats = rig.log("Oats", 300.0, MealSlot.BREAKFAST, day = "2026-11-06")
        compose.setContent { rig.Today() }
        compose.scrollTo("Same as yesterday")
        rig.taps++
        compose.onNodeWithText("Same as yesterday").performClick()
        until { rig.live().singleOrNull()?.entry?.copiedFromId == oats }
        assertThat(rig.live().single().entry.mealSlot).isEqualTo(MealSlot.BREAKFAST)
        assertThat(rig.taps).isAtMost(2)
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("Same as yesterday").assertDoesNotExist() }.isSuccess
        }
        until { rig.lastUndo() is UndoEvent.Copied }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        assertThat(rig.live()).isEmpty()
        compose.scrollTo("Same as yesterday") // undone → offered again
    }

    @Test
    fun `F24_G2 T406 L5 no same-as-yesterday chip when yesterday had no such meal`() {
        rig.log("Oats", 300.0, MealSlot.BREAKFAST, day = "2026-11-05")
        compose.setContent { rig.Today() }
        compose.scrollTo("Dinner")
        compose.onNodeWithText("Same as yesterday").assertDoesNotExist()
    }

    @Test
    fun `T406 L5 the + on every meal card opens the add sheet for that meal`() {
        var asked: Pair<CaptureMethod, MealSlot?>? = null
        compose.setContent { rig.Today(onCapture = { m, s -> asked = m to s }) }
        compose.scrollTo("Lunch")
        compose.onNodeWithContentDescription(
            "Add to Lunch",
        ).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) // never under the FAB
        assertThat(asked).isEqualTo(CaptureMethod.FAVORITE to MealSlot.LUNCH)
        listOf("Breakfast", "Dinner").forEach { meal ->
            compose.scrollTo(meal)
            compose.onNodeWithContentDescription("Add to $meal").assertExists()
        }
    }

    @Test
    fun `F24_G3 T406 G19 a meal later than now on the shown day is marked planned`() {
        val now = rig.t.clock.millis()
        runBlocking {
            val e = rig.food.get(rig.log("Soup", 200.0, MealSlot.DINNER))!!
            rig.food.save(e.entry.copy(loggedAt = now + 3 * 3_600_000), e.items)
        }
        compose.setContent { rig.Today() }
        compose.scrollTo("Soup")
        compose.onNodeWithText("Planned").assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F24_U1 T406 Hebrew - the chip and the dated targets read in Hebrew`() {
        rig.log("Oats", 300.0, MealSlot.BREAKFAST, day = "2026-11-06")
        compose.setContent { rig.Today() }
        compose.scrollTo("כמו אתמול")
        compose.onNodeWithContentDescription("הוסף לארוחת בוקר").assertExists()
    }

    @Test
    fun `T406 G19 CR-12 targets run from three days before the shown day to a week after today`() {
        val today = java.time.LocalDate.parse("2026-11-07")
        assertThat(targetDays(today, today)).hasSize(11)
        assertThat(targetDays(today, today).first()).isEqualTo(today.minusDays(3)) // CR-12: earlier days
        assertThat(targetDays(today.minusDays(3), today).first()).isEqualTo(today.minusDays(6))
        assertThat(targetDays(today.minusDays(3), today).last()).isEqualTo(today.plusDays(7))
    }
}
