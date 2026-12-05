package app.kalil.ui.daylock

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.DayClosedException
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.eventually
import app.kalil.ui.food.DAY_LOCKED_TAG
import app.kalil.ui.food.dayCapture
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T612a (D-94, owner 2026-12-04): on a closed day the Food area and home show „היום סגור ✓ · פתח מחדש“ instead of
 * „+ הוסף“ (one tap reopens); every food capture asks „<day> סגור. לפתוח אותו ולהוסיף?“ first while water, weight and
 * movement don't; the app's one dialog reopens and then runs the same write — or cancels and writes nothing.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T612aDayLockUiTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val today = "2026-11-07"

    @After fun close() = rig.close()

    private fun days() = DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock, changes = rig.food.changes)

    private fun closeToday() = runBlocking { days().setState(today, DayStateKind.COMPLETE) }

    private fun state() = runBlocking { days().get(today)?.state }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    @Test
    fun `F-D94 the Food area of a closed day - the locked line, no per-meal add, no FAB - one tap reopens`() {
        rig.log("Toast", 250.0, MealSlot.BREAKFAST)
        closeToday()
        compose.setContent { rig.Food() }
        compose.eventually { !rig.vm.state.value.loading && rig.vm.state.value.dayComplete }
        compose.onNodeWithTag(DAY_LOCKED_TAG).assertExists()
        val addToMeal = ctx.getString(R.string.add_to_meal_cd, ctx.getString(R.string.slot_lunch))
        compose.onAllNodesWithContentDescription(addToMeal).assertCountEquals(0)
        compose.onAllNodesWithContentDescription(ctx.getString(R.string.capture_camera)).assertCountEquals(0)
        // TalkBack reads one action that says what it does.
        compose.onNodeWithTag(DAY_LOCKED_TAG).assert(
            SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.ContentDescription,
                listOf(ctx.getString(R.string.day_locked_cd)),
            ),
        )
        compose.onNodeWithTag(DAY_LOCKED_TAG).performClick()
        compose.eventually { state() == null && !rig.vm.state.value.dayComplete }
        compose.onNodeWithTag(DAY_LOCKED_TAG).assertDoesNotExist()
        compose.eventually {
            compose.onAllNodesWithContentDescription(addToMeal).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `F-D94 home's Food card on a closed day reads Day closed - Reopen, and reopens in one tap`() {
        closeToday()
        compose.setContent { rig.Today() }
        compose.eventually { !rig.vm.state.value.loading && rig.vm.state.value.dayComplete }
        val pill = ctx.getString(R.string.day_locked_pill)
        compose.eventually { runCatching { compose.onNodeWithText(pill).assertExists() }.isSuccess }
        compose.onNodeWithText(pill).performClick()
        compose.eventually { state() == null }
        val add = ctx.getString(R.string.area_quick_add)
        compose.eventually { runCatching { compose.onNodeWithText(add).assertExists() }.isSuccess }
    }

    @Test
    fun `F-D94 every food capture of a closed day asks first - water, weight and movement never do`() {
        val closed = TodaySamples.lunchtime.copy(dayState = DayStateKind.PARTIAL, day = today, dayOffset = 0)
        val opened = mutableListOf<CaptureMethod>()
        val asked = mutableListOf<String>()
        var pending: (() -> Unit)? = null
        val capture = dayCapture(closed, { m, _ -> opened += m }, { _, _, _ -> }, { _, _ -> }, {}, {
            opened += CaptureMethod.WATER
        }) { day, then ->
            asked += day
            pending = then
        }
        listOf(CaptureMethod.WATER, CaptureMethod.WEIGHT, CaptureMethod.WORKOUT).forEach { capture(it, null) }
        assertThat(opened).containsExactly(CaptureMethod.WATER, CaptureMethod.WEIGHT, CaptureMethod.WORKOUT)
        assertThat(asked).isEmpty()
        for (m in listOf(CaptureMethod.CLAUDE, CaptureMethod.FAVORITE, CaptureMethod.BARCODE, CaptureMethod.MANUAL)) {
            capture(m, MealSlot.LUNCH)
            assertThat(asked.last()).isEqualTo(today)
            assertThat(opened.last()).isNotEqualTo(m) // nothing opened yet
            pending!!.invoke() // „פתח והוסף“ → the same screen
            assertThat(opened.last()).isEqualTo(m)
        }
        // An open day never asks.
        val open = closed.copy(dayState = null)
        dayCapture(open, { m, _ -> opened += m }, { _, _, _ -> }, { _, _ -> }, {}, {}) { _, _ -> asked += "x" }(
            CaptureMethod.FAVORITE,
            null,
        )
        assertThat(asked).doesNotContain("x")
    }

    /** F1-37 (H2-9): the question names its day — today here, Sat 7.11. */
    private val asked get() = ctx.getString(R.string.day_locked_ask, "Saturday · 7.11")

    private fun blockedLog() {
        try {
            runBlocking { rig.food.log(LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)) }
        } catch (_: DayClosedException) {
            // the write path refused it; its ask waits
        }
    }

    @Test
    fun `F-D94 the dialog - Reopen and add reopens the day as its own change, then writes the same item once`() {
        closeToday()
        blockedLog()
        assertThat(rig.live()).isEmpty()
        val vm = DayLockViewModel(rig.food.changes.dayLockAsks, days())
        compose.setContent { KalilTheme { DayLockDialogHost(vm) } }
        compose.onNodeWithText(asked).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.day_locked_open_add)).performClick()
        compose.eventually { rig.live().size == 1 }
        assertThat(state()).isNull()
        compose.onNodeWithText(asked).assertDoesNotExist()
        val kinds = runBlocking { rig.t.db.changeJournalDao().all() }.groupBy { it.groupId }.values
            .map { rows -> rows.first().kind }
        // close, reopen, add: three groups — the reopen is undoable on its own in „שינויים“.
        assertThat(kinds).hasSize(3)
    }

    @Test
    fun `F-D94 the dialog - Cancel writes nothing and keeps the day closed`() {
        closeToday()
        blockedLog()
        val vm = DayLockViewModel(rig.food.changes.dayLockAsks, days())
        compose.setContent { KalilTheme { DayLockDialogHost(vm) } }
        compose.onNodeWithText(ctx.getString(R.string.day_locked_cancel)).performClick()
        compose.onNodeWithText(asked).assertDoesNotExist()
        compose.waitForIdle()
        assertThat(rig.live()).isEmpty()
        assertThat(state()).isEqualTo(DayStateKind.COMPLETE)
        assertThat(rig.food.changes.dayLockAsks.ask.value).isNull()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F-D94 Hebrew - the dialog and the line speak his language, masculine and calm`() {
        closeToday()
        blockedLog()
        val vm = DayLockViewModel(rig.food.changes.dayLockAsks, days())
        compose.setContent { KalilTheme { DayLockDialogHost(vm) } }
        compose.onNodeWithText("יום שבת · 7.11 סגור. לפתוח אותו ולהוסיף?").assertExists()
        compose.onNodeWithText("פתח והוסף").assertExists()
        compose.onNodeWithText("ביטול").assertExists()
        assertThat(ctx.getString(R.string.day_locked_cd)).isEqualTo("היום סגור. פתח מחדש כדי לשנות אוכל")
    }
}
