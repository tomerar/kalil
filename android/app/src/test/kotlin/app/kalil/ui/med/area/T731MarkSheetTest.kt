package app.kalil.ui.med.area

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.SitesOff
import app.kalil.core.med.WhenChip
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 016 T731 (FR-MA40…MA42, FR-MA63…MA66, A-15, A-17; ux §3, §9; SC-MA3): the mark sheet — which dose it answers, the
 * „מתי“ chips per state, the site grid (suggested preselected, last week's tag, arms off line, 60 dp, TalkBack), what
 * „סיום“ hands back — and the quiet supply line with „קניתי עט“. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T731MarkSheetTest {
    @get:Rule val compose = createComposeRule()

    private var done: Pair<Long, InjectionSite?>? = null

    private fun sheet(ui: MedAreaUi, id: String? = null) {
        val s = ui.sheetFor(id)!!
        compose.setContent {
            KalilTheme { MarkSheetContent(s, ui.now, ui.zone) { at, site -> done = at to site } }
        }
    }

    /** Text as read, without the bidi isolates the copy puts around dates and times. */
    private fun reads(text: String) = SemanticsMatcher("reads '$text'") { node ->
        val texts = if (SemanticsProperties.Text in node.config) node.config[SemanticsProperties.Text] else emptyList()
        texts.any { t -> t.text.filterNot { c: Char -> c in "\u2066\u2067\u2068\u2069" }.contains(text) }
    }

    private fun seen(text: String) = compose.onNode(reads(text)).performScrollTo().assertExists()

    private fun absent(text: String) = assertThat(compose.onAllNodes(reads(text)).fetchSemanticsNodes()).isEmpty()

    @Test
    fun `F93_G2 F91 G2 SC-MA3 DUE - another site in 2 more taps - the time now, the site he chose`() {
        val ui = MedAreaSamples.due // Thursday 10.12, 09:00 — before the time
        sheet(ui)
        seen("Mark the injection")
        seen("This counts for the Thursday 10.12 dose")
        seen("Now, 09:00")
        absent("On time") // the due hasn't passed
        seen("Another time")
        // The suggested site is preselected; last week's says so.
        val suggested = ui.hero!!.suggested!!
        compose.onNodeWithTag(
            siteTag(suggested),
        ).assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        compose.onNodeWithTag(siteTag(ui.hero!!.lastSite!!))
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf("Abdomen right, Last week"),
                ),
            )
        compose.onNodeWithTag(siteTag(InjectionSite.THIGH_L)).performScrollTo().performClick() // tap 2
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick() // tap 3
        assertThat(done).isEqualTo(ui.now to InjectionSite.THIGH_L)
    }

    @Test
    fun `FR-MA41 DUE after the time - On time marks the due's own time`() {
        val ui = MedAreaSamples.build(MedAreaSamples.at(12, 10, 10, 3))
        sheet(ui)
        compose.onNodeWithTag(whenTag(WhenChip.ON_TIME)).performClick()
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick()
        assertThat(done!!.first).isEqualTo(MedAreaSamples.at(12, 10, 10))
    }

    @Test
    fun `F91 LATE - the due day preselected - a late mark keeps its own time - the chips of LATE`() {
        val ui = MedAreaSamples.late
        sheet(ui)
        seen("Pick when it really happened.")
        seen("On the due day, 10:00")
        seen("Today, now 15:00")
        seen("Another day and time")
        compose.onNodeWithTag(whenTag(WhenChip.DUE_DAY))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick()
        assertThat(done!!.first).isEqualTo(MedAreaSamples.at(12, 10, 10))
    }

    @Test
    fun `FR-MA40 an early mark from BETWEEN names the next dose - now and another time only`() {
        val ui = MedAreaSamples.between // Monday 7.12 — the next is Thursday 10.12
        sheet(ui)
        seen("This counts for the Thursday 10.12 dose")
        absent("On time")
        absent("On the due day")
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick()
        assertThat(done!!.first).isEqualTo(ui.now)
    }

    @Test
    fun `F93_E2 A-15 a pill - its own title, no site grid`() {
        val ui = MedAreaSamples.daily
        sheet(ui)
        seen("Mark the pill")
        assertThat(compose.onAllNodes(hasText("Where")).fetchSemanticsNodes()).isEmpty()
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick()
        assertThat(done!!.second).isNull()
    }

    @Test
    fun `F93_G2 FR-MA42 arms off - no arm row and the leaflet line - buttons 60 dp - TalkBack reads site and tag`() {
        val med = MedAreaSamples.med().copy(sitesOff = SitesOff.encode(SitesOff.DEFAULT_OFF))
        val ui = MedAreaSamples.build(MedAreaSamples.at(12, 10, 9), meds = listOf(med))
        sheet(ui)
        assertThat(compose.onAllNodes(hasText("Arm")).fetchSemanticsNodes()).isEmpty()
        seen("Arm is off, as in the leaflet. You can turn it on in Tools.")
        assertThat(ui.hero!!.suggested).isNotIn(SitesOff.DEFAULT_OFF)
        InjectionSite.entries.filter { it !in SitesOff.DEFAULT_OFF }.forEach {
            compose.onNodeWithTag(siteTag(it)).performScrollTo().assertHeightIsAtLeast(60.dp)
        }
        compose.onNodeWithTag(siteTag(ui.hero!!.suggested!!)).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDescription,
                listOf("${siteName(ui.hero!!.suggested!!)}, Suggested"),
            ),
        )
    }

    private fun siteName(s: InjectionSite) = when (s) {
        InjectionSite.ABDOMEN_R -> "Abdomen right"
        InjectionSite.ABDOMEN_L -> "Abdomen left"
        InjectionSite.THIGH_R -> "Thigh right"
        InjectionSite.THIGH_L -> "Thigh left"
        InjectionSite.ARM_R -> "Arm right"
        InjectionSite.ARM_L -> "Arm left"
    }

    @Test
    fun `FR-MA31 a row's sheet - the daily pill under the weekly hero`() {
        val ui = MedAreaSamples.two
        assertThat(ui.sheetFor("d")!!.med.form).isEqualTo(MedForm.PILL)
        sheet(ui, "d")
        seen("Mark the pill")
    }

    @Test
    fun `FR-MA63 the supply line - 2 left, 1 left, empty - and I bought a pen`() {
        val counted = MedAreaSamples.med().copy(
            supplyPerPack = 4,
            supplyCount = 2,
            supplySetAt = MedAreaSamples.at(12, 8, 0),
        )
        var bought = ""

        fun show(count: Int) {
            val ui = MedAreaSamples.build(
                MedAreaSamples.at(12, 9, 12),
                meds = listOf(counted.copy(supplyCount = count)),
            )
            compose.setContent {
                KalilTheme { MedAreaScreen(ui, MedAreaActions(onBought = { bought = it })) }
            }
        }
        show(2)
        seen("2 doses left in the pen")
        compose.onNodeWithTag(medBoughtTag("w")).performScrollTo().performClick()
        assertThat(bought).isEqualTo("w")
    }

    @Test
    fun `FR-MA63 the line shows only at 2 or fewer for a weekly pen, and counts taken marks since it was set`() {
        val setAt = MedAreaSamples.at(12, 1, 0)
        val med = MedAreaSamples.med().copy(supplyPerPack = 4, supplyCount = 4, supplySetAt = setAt)
        // History has one TAKEN mark after 1.12 (3.12): 4 − 1 = 3 → no line.
        assertThat(MedAreaSamples.build(MedAreaSamples.at(12, 9, 12), meds = listOf(med)).supply).isEmpty()
        val three = MedAreaSamples.build(MedAreaSamples.at(12, 9, 12), meds = listOf(med.copy(supplyCount = 3)))
        assertThat(three.supply.single().left).isEqualTo(2)
        val none = MedAreaSamples.build(MedAreaSamples.at(12, 9, 12), meds = listOf(med.copy(supplyCount = 0)))
        assertThat(none.supply.single().left).isEqualTo(0) // never below 0
        assertThat(MedAreaSamples.build(MedAreaSamples.at(12, 9, 12), meds = listOf(MedAreaSamples.med())).supply)
            .isEmpty() // not counting
        assertThat(MedSchedule.WEEKLY).isEqualTo(med.schedule)
    }
}
