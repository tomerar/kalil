package app.kalil.ui.med.area

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MarkTime
import app.kalil.core.med.SitesOff
import app.kalil.core.med.WhenChip
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * 016 T736 (QA F93 G1, B1, M1, E1, I1; review D16-01): the mark sheet's other time, its date range, the arm row, the
 * mirrored site grid, a rotation, and the early line before „סיום“. Built from [MedAreaSamples]; invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F93MarkSheetCasesTest {
    @get:Rule val compose = createComposeRule()

    private var done: Pair<Long, InjectionSite?>? = null

    @After fun english() = RuntimeEnvironment.setQualifiers("en")

    private fun sheet(ui: MedAreaUi) {
        val s = ui.sheetFor(null)!!
        compose.setContent { KalilTheme { MarkSheetContent(s, ui.now, ui.zone) { at, site -> done = at to site } } }
    }

    private fun reads(text: String) = SemanticsMatcher("reads '$text'") { node ->
        val texts = if (SemanticsProperties.Text in node.config) node.config[SemanticsProperties.Text] else emptyList()
        texts.any { t -> t.text.filterNot { c: Char -> c in "⁦⁧⁨⁩" }.contains(text) }
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode().boundsInRoot.top

    private fun left(site: InjectionSite) =
        compose.onNodeWithTag(siteTag(site)).performScrollTo().fetchSemanticsNode().boundsInRoot.left

    private fun selected(site: InjectionSite) =
        compose.onNodeWithTag(siteTag(site)).assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))

    @Test
    fun `F93_G1 another time and another site - the dose it counts for is above Done, both are handed back`() {
        val ui = MedAreaSamples.due // Thursday 10.12, 09:00
        sheet(ui)
        compose.onNodeWithTag(whenTag(WhenChip.OTHER)).performClick()
        compose.onNode(hasText("Save")).performClick() // the time picker opens on now
        compose.onNode(reads("Another time")).assertExists()
        compose.onNodeWithTag(siteTag(InjectionSite.THIGH_R)).performScrollTo().performClick()
        val counts = compose.onNode(reads("This counts for the Thursday 10.12 dose")).fetchSemanticsNode()
        assertThat(counts.boundsInRoot.top).isLessThan(top(MED_MARK_DONE_TAG))
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick()
        assertThat(done).isEqualTo(ui.now to InjectionSite.THIGH_R)
    }

    @Test
    fun `F93_B1 A-17 the date picker offers 6 days before the due until today, never tomorrow`() {
        val ui = MedAreaSamples.late // Thursday 10.12 15:00, due 10:00
        val s = ui.sheetFor(null)!!
        assertThat(s.floor).isEqualTo(MarkTime.floor(s.target, null).coerceAtLeast(s.floor))
        val first = Instant.ofEpochMilli(minOf(s.floor, ui.now)).atZone(ui.zone).toLocalDate()
        val today = Instant.ofEpochMilli(ui.now).atZone(ui.zone).toLocalDate()
        assertThat(first).isAtLeast(s.target.date.minusDays(MarkTime.WEEK_BACK_DAYS))
        val dates = markDates(first, today)

        fun ok(d: LocalDate) = dates.isSelectableDate(d.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        assertThat(ok(first)).isTrue()
        assertThat(ok(today)).isTrue()
        assertThat(ok(first.minusDays(1))).isFalse()
        assertThat(ok(today.plusDays(1))).isFalse()
        // Whatever the picker returns, the sheet clamps it: a future time becomes now.
        assertThat(MarkTime.clamp(ui.now + 3_600_000, s.floor, ui.now)).isEqualTo(ui.now)
    }

    @Test
    fun `F93_M1 FR-MA42 arms on - the Arm row shows and can be chosen, arms off - the one line instead`() {
        val on = MedAreaSamples.med().copy(sitesOff = SitesOff.encode(emptySet()))
        val ui = MedAreaSamples.build(MedAreaSamples.at(12, 10, 9), meds = listOf(on))
        sheet(ui)
        compose.onNodeWithTag(siteTag(InjectionSite.ARM_R)).performScrollTo().assertExists()
        assertThat(compose.onAllNodes(reads("Arm is off")).fetchSemanticsNodes()).isEmpty()
        // Never used, so the rotation suggests an arm first (A-12: the oldest last use).
        assertThat(ui.hero!!.suggested).isIn(setOf(InjectionSite.ARM_R, InjectionSite.ARM_L))
        compose.onNodeWithTag(siteTag(InjectionSite.ARM_L)).performScrollTo().performClick()
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick()
        assertThat(done!!.second).isEqualTo(InjectionSite.ARM_L)
    }

    @Test
    fun `F93_E1 the site grid is mirrored - Right is the right column in Hebrew, the left one in English`() {
        sheet(MedAreaSamples.due)
        assertThat(left(InjectionSite.ABDOMEN_R)).isLessThan(left(InjectionSite.ABDOMEN_L))
        assertThat(left(InjectionSite.THIGH_R)).isLessThan(left(InjectionSite.THIGH_L))
    }

    @Test
    fun `F93_E1 in Hebrew Right is the right column`() {
        RuntimeEnvironment.setQualifiers("+iw")
        sheet(MedAreaSamples.due)
        assertThat(left(InjectionSite.ABDOMEN_R)).isGreaterThan(left(InjectionSite.ABDOMEN_L))
        assertThat(left(InjectionSite.THIGH_R)).isGreaterThan(left(InjectionSite.THIGH_L))
    }

    @Test
    fun `F93_I1 a rotation keeps the chosen time and site`() {
        val ui = MedAreaSamples.build(MedAreaSamples.at(12, 10, 10, 3)) // after the due time
        val s = ui.sheetFor(null)!!
        val restore = StateRestorationTester(compose)
        restore.setContent {
            KalilTheme { MarkSheetContent(s, ui.now, ui.zone) { at, site -> done = at to site } }
        }
        compose.onNodeWithTag(whenTag(WhenChip.ON_TIME)).performClick()
        compose.onNodeWithTag(siteTag(InjectionSite.THIGH_L)).performScrollTo().performClick()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag(whenTag(WhenChip.ON_TIME))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        selected(InjectionSite.THIGH_L)
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performScrollTo().performClick()
        assertThat(done).isEqualTo(MedAreaSamples.at(12, 10, 10) to InjectionSite.THIGH_L)
    }

    @Test
    fun `D16-01 A-26 an early mark two or more days before the due says its reminder won't ring, before Done`() {
        sheet(MedAreaSamples.between) // Monday 7.12 — the next is Thursday 10.12
        val note = compose.onNodeWithTag(MED_MARK_EARLY_NOTE_TAG).performScrollTo()
        note.assert(reads("The Thursday 10.12 reminder won't ring."))
        assertThat(top(MED_MARK_EARLY_NOTE_TAG)).isLessThan(top(MED_MARK_DONE_TAG))
    }

    @Test
    fun `D16-01 no early line on the due day, the evening before, or with the reminder off`() {
        val quiet = MedAreaSamples.med().copy(reminderOn = false)
        val cases = listOf(
            MedAreaSamples.due,
            MedAreaSamples.eve,
            MedAreaSamples.build(MedAreaSamples.at(12, 7, 12), meds = listOf(quiet)),
        )
        var shown by mutableStateOf(cases.first())
        compose.setContent {
            val ui = shown
            KalilTheme { MarkSheetContent(ui.sheetFor(null)!!, ui.now, ui.zone) { _, _ -> } }
        }
        cases.forEach { ui ->
            shown = ui
            compose.waitForIdle()
            assertThat(compose.onAllNodes(hasTestTag(MED_MARK_EARLY_NOTE_TAG)).fetchSemanticsNodes()).isEmpty()
        }
    }
}
