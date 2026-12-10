package app.kalil.ui.med.area

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.HeroKind
import app.kalil.core.med.HeroState
import app.kalil.core.med.MedSchedule
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.hypot

/**
 * 016 T730b (FR-MA10…MA13, FR-MA20…MA35, A-3, A-4, A-21, A-26; QA F91/F93): the page's order and words in every hero
 * state, its one pill, the ring's centred block at 200 % font, the rows and the empty state. Built from
 * [MedAreaSamples] through the real rules. English; invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T730bMedAreaTest {
    @get:Rule val compose = createComposeRule()

    private var called = ""

    private val actions = MedAreaActions(
        hero = MedHeroActions(onSheet = { called = "sheet" }, onSkip = { called = "skip" }),
        onMarkNow = { called = "mark" },
        onSheet = { called = "pillSheet" },
        onFeel = { called = "feel" },
        onLearn = { called = "learn" },
        onTools = { called = "tools" },
        onAdd = { called = "add" },
        onRowMark = { called = "row:$it" },
        onFixNotifications = { called = "fix" },
    )

    private fun show(ui: MedAreaUi, notificationsOff: Boolean = false) =
        compose.setContent { KalilTheme { MedAreaScreen(ui, actions, notificationsOff = notificationsOff) } }

    private fun seen(text: String) = compose.onNode(hasText(text, substring = true)).performScrollTo().assertExists()

    @Test
    fun `F91 G2 DUE - today, the time, last week's site, the suggested site, one tap marks now`() {
        val ui = MedAreaSamples.due
        assertThat(ui.hero!!.state.kind).isEqualTo(HeroKind.DUE)
        show(ui)
        seen("Today, Thursday")
        compose.onNode(hasText("10:00", substring = true) and isHeading()).assertExists()
        seen("Last week: ") // the previous mark's site
        seen("Suggested site: ")
        compose.onNodeWithText("Another time or site").performClick()
        assertThat(called).isEqualTo("sheet")
        compose.onNodeWithText("I took it").performClick()
        assertThat(called).isEqualTo("mark")
        // FR-MA10: the header names the hero medication in one line.
        compose.onNode(hasText("Example injection", substring = true) and hasText("2.5 mg", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun `F91 LATE - not marked yet, his instructions, I didn't take it, the pill opens the sheet`() {
        show(MedAreaSamples.late)
        seen("The Thursday ")
        seen("isn't marked yet")
        seen("Whatever happened, we'll record it as it was.")
        compose.onNodeWithTag(MED_INSTRUCTIONS_TAG).performScrollTo().assertExists()
        seen("Your instructions")
        compose.onNodeWithText("I didn't take it").performScrollTo().performClick()
        assertThat(called).isEqualTo("skip")
        compose.onNodeWithText("I took it…").performClick()
        assertThat(called).isEqualTo("pillSheet")
    }

    @Test
    fun `F91 EVE - tomorrow, get ready tonight, Already took it opens the sheet`() {
        show(MedAreaSamples.eve)
        seen("Tomorrow, Thursday")
        seen("Get ready tonight, mark it tomorrow.")
        compose.onNodeWithText("Already took it").performClick()
        assertThat(called).isEqualTo("pillSheet")
    }

    @Test
    fun `F91 TAKEN - taken today, the time, the next one, the feel pill`() {
        show(MedAreaSamples.taken)
        seen("Taken today")
        seen("10:03")
        seen("Next: Thursday ")
        compose.onNodeWithText("How are you feeling?").performClick()
        assertThat(called).isEqualTo("feel")
    }

    @Test
    fun `F91 EARLY - taken early, counted for Thursday, the reminder won't ring`() {
        val ui = MedAreaSamples.early
        assertThat(ui.hero!!.state.kind).isEqualTo(HeroKind.EARLY)
        show(ui)
        seen("Taken early, Tuesday ")
        seen("Counted for Thursday")
        seen("The Thursday reminder won't ring. In Kalil your usual day is still Thursday.")
    }

    @Test
    fun `F91 SKIPPED - this week not taken, recorded as it was`() {
        show(MedAreaSamples.skipped)
        seen("This week")
        seen("Not taken")
        seen("Recorded as it was. Next: Thursday ")
    }

    @Test
    fun `F91 BETWEEN - next injection, the weekday, in 3 days, the last one, I took it early`() {
        show(MedAreaSamples.between)
        seen("Next injection")
        seen("in 3 days")
        seen("Last: Thursday ")
        compose.onNodeWithText("I took it early").performScrollTo().performClick()
        assertThat(called).isEqualTo("sheet")
    }

    @Test
    fun `FR-MA30 daily - today and the time, 7 dots newest on the right, no ring`() {
        val ui = MedAreaSamples.daily
        assertThat(ui.hero!!.schedule).isEqualTo(MedSchedule.DAILY)
        assertThat(ui.hero!!.dots).hasSize(7)
        show(ui)
        seen("Today · ")
        compose.onNodeWithTag(MED_DOTS_TAG).assertExists()
        compose.onNode(hasTestTag(MED_RING_TAG), useUnmergedTree = true).assertDoesNotExist()
        // 4–9.12: five taken, one not taken; the 10th still open.
        compose.onNode(hasTestTag(MED_DOTS_TAG)).assertExists()
        assertThat(ui.hero!!.dots.count { it == app.kalil.core.med.DoseStatus.TAKEN }).isEqualTo(5)
        assertThat(ui.hero!!.dots.last()).isNull()
    }

    @Test
    fun `FR-MA34 two medications - the weekly DUE is the hero, the daily pill a row with its circle`() {
        val ui = MedAreaSamples.two
        assertThat(ui.hero!!.med.id).isEqualTo("w")
        assertThat(ui.rows.map { it.med.id }).containsExactly("d")
        show(ui)
        compose.onNodeWithTag(medRowTag("d")).performScrollTo().assertExists()
        compose.onNodeWithTag(medRowMarkTag("d")).performScrollTo().performClick()
        assertThat(called).isEqualTo("row:d")
    }

    @Test
    fun `FR-MA35 empty - no medication yet, only Short reads, the pill adds`() {
        show(MedAreaSamples.empty)
        seen("No medication here yet")
        compose.onNodeWithTag(MED_LEARN_TAG).performScrollTo().assertExists()
        compose.onNodeWithTag(MED_FEEL_TAG).assertDoesNotExist()
        compose.onNodeWithTag(MED_TOOLS_TAG).assertDoesNotExist()
        compose.onNodeWithText("Add a medication").performClick()
        assertThat(called).isEqualTo("add")
    }

    @Test
    fun `A-3 all ended - treatments have ended, add a medication`() {
        val ended = MedAreaSamples.build(
            MedAreaSamples.at(12, 30, 12),
            meds = listOf(MedAreaSamples.med(endedDay = "2026-12-04")),
        )
        assertThat(ended.allEnded).isTrue()
        show(ended)
        seen("Your treatments have ended")
        seen("No medication here yet")
    }

    @Test
    fun `FR-MA11 order - notifications off first, then the hero, the rows and the three rows`() {
        show(MedAreaSamples.two, notificationsOff = true)
        val top = { tag: String -> compose.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode().boundsInRoot.top }
        val off = compose.onNodeWithTag(MED_NOTIF_OFF_TAG).fetchSemanticsNode().boundsInRoot.top
        val hero = top(MED_HERO_TAG)
        assertThat(off).isLessThan(hero)
        assertThat(top(MED_ROWS_TAG)).isGreaterThan(hero)
        assertThat(top(MED_FEEL_TAG)).isGreaterThan(top(MED_ROWS_TAG))
        assertThat(top(MED_LEARN_TAG)).isGreaterThan(top(MED_FEEL_TAG))
        assertThat(top(MED_TOOLS_TAG)).isGreaterThan(top(MED_LEARN_TAG))
        compose.onNodeWithText("Turn on").performScrollTo().performClick()
        assertThat(called).isEqualTo("fix")
    }

    @Test
    fun `A-26 a late previous mark - the fact line, his instructions, and the pill opens the sheet`() {
        val base = MedAreaSamples.due
        val prev = app.kalil.core.med.DoseMark(
            "x",
            "w",
            app.kalil.core.med.DoseStatus.TAKEN,
            takenAt = MedAreaSamples.at(12, 5, 11),
        )
        val ui = base.copy(hero = base.hero!!.copy(state = base.hero!!.state.copy(previousLate = prev)))
        assertThat(ui.pill()).isEqualTo(MedPill.SHEET_LATE)
        show(ui)
        compose.onNodeWithTag(MED_INSTRUCTIONS_TAG).performScrollTo().assertExists()
        compose.onNodeWithText("I took it…").performClick()
        assertThat(called).isEqualTo("pillSheet")
    }

    @Test
    fun `FR-MA13 the pill per state`() {
        assertThat(MedAreaSamples.due.pill()).isEqualTo(MedPill.MARK_NOW)
        assertThat(MedAreaSamples.late.pill()).isEqualTo(MedPill.SHEET_LATE)
        assertThat(MedAreaSamples.eve.pill()).isEqualTo(MedPill.SHEET_EVE)
        listOf(MedAreaSamples.taken, MedAreaSamples.early, MedAreaSamples.skipped, MedAreaSamples.between).forEach {
            assertThat(it.pill()).isEqualTo(MedPill.FEEL)
        }
        assertThat(MedAreaSamples.empty.pill()).isEqualTo(MedPill.ADD)
        assertThat(MedAreaSamples.daily.pill()).isEqualTo(MedPill.MARK_NOW)
    }

    @Test
    fun `FR-MA23 the ring's centre block stays inside the stroke at 200 percent, Hebrew`() {
        RuntimeEnvironment.setQualifiers("+iw")
        RuntimeEnvironment.setFontScale(2f)
        try {
            var shown by mutableStateOf(MedAreaSamples.between)
            compose.setContent {
                val ui = shown
                KalilTheme { MedHero(ui.hero!!, ui.now, ui.zone, ui.dayStartHour, MedHeroActions()) }
            }
            listOf(MedAreaSamples.between, MedAreaSamples.eve, MedAreaSamples.due, MedAreaSamples.taken).forEach { ui ->
                shown = ui
                compose.waitForIdle()
                val ring = compose.onNode(
                    hasTestTag(MED_RING_TAG),
                    useUnmergedTree = true,
                ).fetchSemanticsNode().boundsInRoot
                val centre = compose.onNode(hasTestTag(MED_RING_CENTRE_TAG), useUnmergedTree = true)
                    .fetchSemanticsNode().boundsInRoot
                val density = compose.density.density
                // The inner edge of the 10 dp stroke.
                val inner = ring.width / 2 - 10 * density
                assertThat(corner(ring, centre)).isLessThan(inner)
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
        }
    }

    /** The farthest corner of [centre] from the ring's middle. */
    private fun corner(ring: Rect, centre: Rect): Float {
        val cx = ring.center.x
        val cy = ring.center.y
        return listOf(centre.topLeft, centre.topRight, centre.bottomLeft, centre.bottomRight)
            .maxOf { hypot(it.x - cx, it.y - cy) }
    }

    @Test
    fun `FR-MA05 no bubble anywhere on the page`() {
        show(MedAreaSamples.due)
        val bubbles = compose.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(app.kalil.ui.components.BubbleKindKey),
            true,
        ).fetchSemanticsNodes()
        assertThat(bubbles).isEmpty()
        compose.onNodeWithTag(MED_HERO_TAG).assertIsDisplayed()
    }

    @Test
    fun `HeroState NONE everywhere - no hero, the empty state`() {
        val ui = MedAreaUi(loaded = true, on = true, hero = null)
        assertThat(ui.pill()).isEqualTo(MedPill.ADD)
        assertThat(HeroState(HeroKind.NONE).kind).isEqualTo(HeroKind.NONE)
    }
}
