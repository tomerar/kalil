package app.kalil.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.ui.eventually
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.math.tan

/**
 * 011 T604 F60 "Scroll never deletes" (FR-H50, G-1, SC-H1): no gesture on a meal row deletes it — diagonal drags
 * (dx = 0.6·dy and 1.2·dy), fast flings and full horizontal swipes, in both directions, LTR and RTL. Delete keeps two
 * visible ways (the ⋮ menu, 2 taps — the 1.8 pin of SC-H4 — and selection mode) plus the TalkBack action „מחק“.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F60NoSwipeDeleteTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private val names = (1..20).map { "Food $it" }

    private fun logTwenty() = names.forEachIndexed { i, n ->
        rig.log(n, 100.0 + i, MealSlot.entries[i % MealSlot.entries.size])
    }

    /** Every gesture a scrolling thumb makes, over one row — each from the row's bounds at that moment. */
    private fun scrub(name: String) {
        val gestures: List<androidx.compose.ui.test.TouchInjectionScope.() -> Unit> = buildList {
            // Full horizontal swipes (the 1.8 delete) and flings, both ways.
            add { swipeLeft(startX = right - 8f, endX = left + 8f) }
            add { swipeRight(startX = left + 8f, endX = right - 8f) }
            add { swipeLeft(startX = right - 8f, endX = left + 8f, durationMillis = 50) }
            add { swipeRight(startX = left + 8f, endX = right - 8f, durationMillis = 50) }
            // Diagonal drags: dx = 0.6·dy and dx = 1.2·dy, both ways, slow and fast.
            listOf(0.6f, 1.2f).forEach { k ->
                listOf(1f, -1f).forEach { sign ->
                    add { swipe(center, Offset(center.x + sign * k * height * 2f, center.y + height * 2f), 300) }
                    add { swipe(center, Offset(center.x + sign * k * height * 2f, center.y - height * 2f), 60) }
                }
            }
        }
        gestures.forEach { g ->
            compose.scrollTo(name)
            compose.onNodeWithText(name).performTouchInput(g)
            compose.waitForIdle()
        }
    }

    /** A delete is written off the main thread: give it time to land before counting. */
    private fun settle() {
        repeat(SETTLE_ROUNDS) {
            Thread.sleep(SETTLE_MS)
            compose.waitForIdle()
        }
    }

    @Test
    fun `F60_B2 a day of 20 meals - diagonal drags, flings and full swipes over every row delete nothing`() {
        logTwenty()
        compose.setContent { rig.Food() }
        names.forEach { scrub(it) }
        settle()
        assertThat(rig.live()).hasSize(20)
        assertThat(rig.lastUndo()).isNull()
    }

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi", fontScale = 2f)
    fun `F60_E2 RTL Hebrew at 360 dp and 200 percent - no gesture deletes`() {
        logTwenty()
        compose.setContent { rig.Food() }
        names.take(6).forEach { scrub(it) }
        settle()
        assertThat(rig.live()).hasSize(20)
    }

    @Test
    fun `F60_U1 FR-H50 delete keeps its visible way (more, Delete = 2 taps) and its TalkBack action`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        rig.log("Tea", 2.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Food() }
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            compose.onNodeWithText("Delete").tap()
        }
        compose.eventually { rig.live().size == 1 }
        assertThat(rig.taps).isEqualTo(2)
        val actions = compose.onNode(hasText("Tea") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertThat(actions).contains("Delete")
        assertThat(compose.onAllNodesWithText("Tea").fetchSemanticsNodes()).isNotEmpty()
    }

    /**
     * F60 R1 (added 1.9.1 finish): after the fling session the process dies — Food reopens with the same 20 entries,
     * the journal has nothing new, and the bar (rebuilt) shows the same newest add, never a delete.
     */
    @Test
    fun `F60_R1 flings then a process death - the same 20 entries, nothing journaled, the bar on the same add`() {
        logTwenty()
        var alive by androidx.compose.runtime.mutableStateOf(true)
        compose.setContent { if (alive) rig.Food() }
        compose.scrollTo("Food 1")
        val before = journalRows()
        compose.eventually { rig.barOnNewest() }
        val shown = rig.bar.state.value!!.group.groupId
        flingList()
        settle()
        alive = false // the process dies: the screen and its view models go
        compose.waitForIdle()
        rig.restart()
        val bar = app.kalil.ui.changes.ChangeBarViewModel(
            app.kalil.data.journal.ChangeJournalRepository(rig.t.db, rig.food.changes),
            rig.t.dayClock,
        )
        alive = true
        compose.scrollTo("Food 20")
        assertThat(rig.live()).hasSize(20)
        assertThat(journalRows()).isEqualTo(before)
        compose.eventually { bar.state.value != null }
        assertThat(bar.state.value!!.group.groupId).isEqualTo(shown)
        assertThat(bar.state.value!!.group.kind).isEqualTo(app.kalil.core.journal.Kind.ADD)
    }

    private fun journalRows() = runBlocking { rig.t.db.changeJournalDao().count() }

    /** The thumb flicks the whole list: fast swipes from the bottom up, then back down. */
    private fun flingList(times: Int = FLINGS) {
        val list = compose.onNode(hasScrollToNodeAction())
        repeat(times) {
            list.performTouchInput { swipeUp(startY = bottom - 8f, endY = top + 8f, durationMillis = 80) }
            compose.waitForIdle()
        }
        repeat(times) {
            list.performTouchInput { swipeDown(startY = top + 8f, endY = bottom - 8f, durationMillis = 80) }
            compose.waitForIdle()
        }
    }

    /** Diagonal flicks at [degrees] from the horizontal, both ways across and both ways along, slow and fast. */
    private fun diagonal(name: String, degrees: Double) {
        val along = 2f // rows of travel
        listOf(1f, -1f).forEach { across ->
            listOf(1f to 300L, -1f to 60L).forEach { (up, ms) ->
                compose.scrollTo(name)
                compose.onNodeWithText(name).performTouchInput {
                    val dy = height * along
                    val dx = (dy / tan(Math.toRadians(degrees))).toFloat()
                    swipe(center, Offset(center.x + across * dx, center.y + up * dy), ms)
                }
                compose.waitForIdle()
            }
        }
    }

    @Test
    fun `F60_G1 F79_B1 SC-H1 a day of 20 entries flung up and down - nothing deleted, nothing journaled, no Undo`() {
        logTwenty()
        compose.setContent { rig.Food() }
        compose.scrollTo("Food 1")
        val before = journalRows()
        flingList()
        settle()
        assertThat(rig.live()).hasSize(20)
        assertThat(journalRows()).isEqualTo(before)
        assertThat(rig.lastUndo()).isNull()
    }

    @Test
    fun `F60_B1 SC-H1 diagonal flings at 30, 45 and 60 degrees over every row - nothing deleted or journaled`() {
        logTwenty()
        compose.setContent { rig.Food() }
        compose.scrollTo("Food 1")
        val before = journalRows()
        names.forEach { name -> listOf(30.0, 45.0, 60.0).forEach { diagonal(name, it) } }
        settle()
        assertThat(rig.live()).hasSize(20)
        assertThat(journalRows()).isEqualTo(before)
        assertThat(rig.lastUndo()).isNull()
    }

    @Test
    fun `F60_M1 scrolling while the change bar shows a change deletes nothing - the bar keeps its sentence`() {
        logTwenty()
        compose.setContent { rig.Food() }
        compose.waitUntilAtLeastOneExists(hasText("Added:", substring = true), 10_000)
        val before = journalRows()
        flingList(times = 3)
        names.take(6).forEach { scrub(it) }
        flingList(times = 3)
        settle()
        assertThat(rig.live()).hasSize(20)
        assertThat(journalRows()).isEqualTo(before)
        compose.onNode(hasText("Added:", substring = true)).assertExists()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 2f)
    fun `F60_E1 LTR English at 360 dp and 200 percent - flings and diagonals delete nothing`() {
        logTwenty()
        compose.setContent { rig.Food() }
        compose.scrollTo("Food 1")
        val before = journalRows()
        flingList()
        names.take(6).forEach { name ->
            scrub(name)
            listOf(30.0, 45.0, 60.0).forEach { diagonal(name, it) }
        }
        settle()
        assertThat(rig.live()).hasSize(20)
        assertThat(journalRows()).isEqualTo(before)
    }
}

private const val FLINGS = 6

private const val SETTLE_ROUNDS = 5
private const val SETTLE_MS = 100L
