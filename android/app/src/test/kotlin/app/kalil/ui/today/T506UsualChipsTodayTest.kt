package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.food.UndoEvent
import app.kalil.ui.eventually
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 006 T506 (FR-B13, A-11): "usual now" chips under the meal in state NOW on Today — 1 tap, Undo, dismiss. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T506UsualChipsTodayTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()).apply { withUsualNow = true } }

    @After fun close() {
        repeat(3) {
            compose.waitForIdle()
            Thread.sleep(150)
        }
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun chips() = rig.vm.usualChips.value?.chips.orEmpty()

    private fun showToday() {
        compose.setContent { rig.Food() }
        until { !rig.vm.state.value.loading }
        rig.vm.refreshUsualChips()
        until { chips().isNotEmpty() }
    }

    private fun chipMatcher(name: String) =
        hasContentDescription("Log $name", substring = true) and hasContentDescription("usual", substring = true)

    /** The chip, scrolled into the lazy list first (an item off screen isn't composed). */
    private fun chipNode(name: String): androidx.compose.ui.test.SemanticsNodeInteraction {
        runCatching {
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                .performScrollToNode(chipMatcher(name))
        }
        return compose.onNode(chipMatcher(name))
    }

    @Test
    fun `F35_G3 SC-B3 a Today chip logs its usual amount into the current meal in 1 tap, Undo works`() {
        showToday()
        assertThat(rig.vm.usualChips.value!!.slot).isEqualTo(MealSlot.LUNCH)
        assertThat(chips().size).isAtMost(3)
        val chip = chips().first()
        chipNode(chip.name).performClick() // the only tap (SC-B3: Today chip = 1)
        until { rig.live().isNotEmpty() }
        val e = rig.live().single()
        assertThat(e.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(e.kcal.toInt()).isIn(listOf(chip.kcal - 1, chip.kcal, chip.kcal + 1))
        // the meal now has an entry: it is LOGGED, and the chips are gone (FR-B13)
        until { runCatching { chipNode(chip.name).assertDoesNotExist() }.isSuccess }
        val undo = rig.lastUndo() as UndoEvent.Logged
        assertThat(runBlocking { rig.food.undo(undo) }).isTrue()
        until { rig.live().isEmpty() }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F35_G3 at 200 percent the chip still logs in 1 tap`() {
        showToday()
        val chip = chips().first()
        chipNode(chip.name).performClick()
        until { rig.live().size == 1 }
    }

    @Test
    fun `F35_B1 selection mode and a Sick day hide the chips (A-11)`() {
        showToday()
        val chip = chips().first()
        chipNode(chip.name).assertExists()
        // a Sick day
        runBlocking {
            app.kalil.lifemode.LifeModeRepository(rig.t.db, rig.t.dayClock).set(app.kalil.core.layout.LifeMode.SICK)
        }
        until { rig.vm.state.value.lifeMode == app.kalil.core.layout.LifeMode.SICK }
        compose.waitForIdle()
        chipNode(chip.name).assertDoesNotExist()
        // and the source leaves Sick days out of the counting (excluded days) — the rule is in :core UsualChipsRuleTest
    }

    @Test
    fun `F35_B1 selection mode hides the chips`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        showToday()
        val chip = chips().first()
        chipNode(chip.name).assertExists()
        rig.vm.entryActions().onSelect(id)
        until { rig.vm.selection.value.isNotEmpty() }
        compose.waitForIdle()
        chipNode(chip.name).assertDoesNotExist()
    }

    @Test
    fun `F35_I1 the chips are recomputed on resume only - never while Today is visible`() {
        showToday()
        val first = chips()
        // he dismisses one elsewhere and an hour passes: nothing moves while Today is on screen
        runBlocking {
            rig.local.setDismissed(first.first().food.let { (it as app.kalil.food.UsualFood.Basic).food.id }, true)
        }
        rig.t.advance(3_600_000L)
        compose.waitForIdle()
        assertThat(chips()).isEqualTo(first)
        // the app comes back (resume) → recomputed
        rig.vm.refreshUsualChips()
        until { chips() != first }
        assertThat(chips().map { it.key }).doesNotContain(first.first().key)
    }

    @Test
    fun `T506 A-10 the TalkBack action dismisses a chip, Undo brings it back`() {
        showToday()
        val chip = chips().first()
        val node = chipNode(chip.name)
        val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { actions.first { it.label == "Don't suggest" }.action() }
        until { chips().none { it.key == chip.key } }
        assertThat(runBlocking { rig.local.dismissedFoods() }).isNotEmpty()
        rig.vm.undoUsualDismiss()
        until { chips().any { it.key == chip.key } }
    }

    /**
     * D20 (R18, owner 2026-12-04): „אל תציע“ keeps its own snackbar „Won't be suggested · Undo“ — it is a suggestion
     * setting, not a data change, so it never takes the change bar and writes nothing to the journal.
     */
    @Test
    fun `D20 R18 Don't suggest answers with its snackbar and its Undo, never the change bar`() {
        compose.setContent {
            val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
            rig.Food(snackbar = snackbar)
            app.kalil.ui.theme.KalilTheme { app.kalil.ui.food.EntryEvents(rig.vm, snackbar) }
        }
        until { !rig.vm.state.value.loading }
        rig.vm.refreshUsualChips()
        until { chips().isNotEmpty() }
        val journal = runBlocking { rig.t.db.changeJournalDao().count() }
        val bar = rig.bar.state.value?.group?.groupId
        val chip = chips().first()
        chipNode(chip.name).performTouchInput { longClick() }
        until { runCatching { compose.onNode(hasText("Don't suggest")).assertExists() }.isSuccess }
        compose.onNode(hasText("Don't suggest")).performClick()
        until { chips().none { it.key == chip.key } }
        compose.waitUntilAtLeastOneExists(hasText("Won't be suggested"), 10_000)
        assertThat(runBlocking { rig.t.db.changeJournalDao().count() }).isEqualTo(journal)
        assertThat(rig.bar.state.value?.group?.groupId).isEqualTo(bar)
        compose.onNode(
            hasText("Undo") and !androidx.compose.ui.test.hasAnyAncestor(
                androidx.compose.ui.test.hasTestTag(app.kalil.ui.changes.CHANGE_BAR_TAG),
            ),
        ).performClick()
        until { chips().any { it.key == chip.key } }
        assertThat(runBlocking { rig.t.db.changeJournalDao().count() }).isEqualTo(journal)
    }

    @Test
    fun `T511 finding 4 dont suggest by long-press on the chip, or its own 48 dp More button outside the chip`() {
        showToday()
        val chip = chips().first()
        chipNode(chip.name).performTouchInput { longClick() }
        until { runCatching { compose.onNode(hasText("Don't suggest")).assertExists() }.isSuccess }
        compose.onNode(hasText("Don't suggest")).performClick()
        until { chips().none { it.key == chip.key } }
        rig.vm.undoUsualDismiss()
        until { chips().any { it.key == chip.key } }
        // the visible ⋮: a labelled button with a 48 dp touch target, not a node inside the chip
        val more = compose.onNode(hasContentDescription("More for ${chip.name}"))
        val touch = more.fetchSemanticsNode().touchBoundsInRoot
        val density = more.fetchSemanticsNode().layoutInfo.density.density
        assertThat(touch.width / density).isAtLeast(48f)
        assertThat(touch.height / density).isAtLeast(48f)
        // and the chip itself: a 48 dp touch target too
        val chipTouch = chipNode(chip.name).fetchSemanticsNode().touchBoundsInRoot
        assertThat(chipTouch.height / density).isAtLeast(48f)
        chipNode(chip.name).onChildren().filter(hasClickAction()).assertCountEquals(0)
        more.performClick()
        until { runCatching { compose.onNode(hasText("Don't suggest")).assertExists() }.isSuccess }
    }
}
