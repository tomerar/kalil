package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.HeroKind
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.med.MedDraft
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/**
 * 1.9.8 T737 (the owner's phone check of 1.9.7): the injection site is always the one he chose.
 * - BUG-207: a History correction opened on the due time and the rotation's next site, so „סיום“ rewrote both.
 * - BUG-208: one tap on „סימנתי שלקחתי“ saved the suggested site without showing it — now the sheet opens with it.
 * - BUG-209: the hero's site chip opens Tools › History, where a taken dose says „שנה שעה או מקום“.
 * - BUG-210: undoing a mark said „הוסר שוב:“ with nothing after it — now „הסימון בוטל“.
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T737SiteFixesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val zone = ZoneId.of("Asia/Bangkok")

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun textShown(text: String) =
        compose.onAllNodes(hasText(text, substring = true), true).fetchSemanticsNodes().isNotEmpty()

    private fun scrollTo(tag: String) = until {
        shown(tag) ||
            runCatching {
                compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
            }.isSuccess
    }

    private fun click(tag: String) {
        scrollTo(tag)
        compose.onNode(hasTestTag(tag), true).performClick()
    }

    private fun selected(site: InjectionSite) = compose.onNode(hasTestTag(siteTag(site)), true)
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDate.of(2026, 11, day).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    /** A weekly injection (or [form]) on [weekday] at [minute]; the module on, its intro and news seen. */
    private fun medication(
        form: MedForm = MedForm.INJECTION,
        weekday: Int = 4,
        minute: Int = 18 * 60,
    ): String = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        rig.local.markMedAreaNewSeen()
        rig.med.saveMedication(
            MedDraft("Example injection", form, MedSchedule.WEEKLY, weekday, minute, "2.5 mg", startDay = "2026-10-15"),
        )
        rig.med.medications().single().id
    }

    private fun row(id: String) = runBlocking { rig.med.doses() }.single { it.id == id }

    /** Thursday 5.11 taken at 18:40 in the belly, right. */
    private fun takenRight(id: String): String = runBlocking {
        rig.med.answerDue(
            id,
            DueDose(id, LocalDate.of(2026, 11, 5), at(5, 18)),
            DoseStatus.TAKEN,
            takenAt = at(5, 18, 40),
            site = InjectionSite.ABDOMEN_R,
        )
        DoseIds.scheduled(id, LocalDate.of(2026, 11, 5))
    }

    private fun historyEdit(key: String) {
        compose.setContent { rig.MedTools(target = MED_TOOLS_HISTORY) }
        until { rig.toolsVm.ui.value.history.isNotEmpty() }
        click(historyLineTag(key))
        until { shown(MED_HIST_EDIT_TAG) }
    }

    @Test
    fun `BUG-207 a taken dose corrected from History opens on its own time and site - Done changes nothing`() {
        val key = takenRight(medication())
        historyEdit(key)
        assertThat(textShown("Change time or site")).isTrue()
        click(MED_HIST_TAKEN_TAG)
        until { shown(MED_MARK_DONE_TAG) }
        selected(InjectionSite.ABDOMEN_R)
        click(MED_MARK_DONE_TAG)
        compose.waitForIdle()
        until { !shown(MED_MARK_DONE_TAG) }
        val dose = row(key)
        assertThat(dose.site).isEqualTo(InjectionSite.ABDOMEN_R)
        assertThat(dose.takenAt).isEqualTo(at(5, 18, 40))
    }

    @Test
    fun `BUG-207 BUG-209 the site of a taken dose is fixed from History - the same row, its time kept`() {
        val key = takenRight(medication())
        historyEdit(key)
        click(MED_HIST_TAKEN_TAG)
        until { shown(MED_MARK_DONE_TAG) }
        click(siteTag(InjectionSite.ABDOMEN_L))
        click(MED_MARK_DONE_TAG)
        until { row(key).site == InjectionSite.ABDOMEN_L }
        assertThat(row(key).takenAt).isEqualTo(at(5, 18, 40))
        assertThat(runBlocking { rig.med.doses() }.count { it.status == DoseStatus.TAKEN }).isEqualTo(1)
    }

    @Test
    fun `BUG-208 I took it on an injection opens the sheet with the suggested site - nothing written before Done`() {
        val id = medication(weekday = 6, minute = 13 * 60 + 30) // Saturday 13:30: DUE now (13:00)
        compose.setContent { rig.MedAreaHost() }
        until { rig.areaVm.ui.value.hero?.state?.kind == HeroKind.DUE }
        val suggested = rig.areaVm.ui.value.hero!!.suggested!!
        compose.onNode(hasText("I took it"), true).performClick()
        until { shown(MED_MARK_DONE_TAG) }
        assertThat(runBlocking { rig.med.doses() }).isEmpty()
        selected(suggested)
        click(siteTag(InjectionSite.THIGH_R))
        click(MED_MARK_DONE_TAG)
        val key = DoseIds.scheduled(id, LocalDate.of(2026, 11, 7))
        until { runBlocking { rig.med.doses() }.any { it.id == key } }
        assertThat(row(key).site).isEqualTo(InjectionSite.THIGH_R)
    }

    @Test
    fun `BUG-208 a pill is still marked in one tap`() {
        val id = medication(form = MedForm.PILL, weekday = 6, minute = 13 * 60 + 30)
        compose.setContent { rig.MedAreaHost() }
        until { rig.areaVm.ui.value.hero?.state?.kind == HeroKind.DUE }
        compose.onNode(hasText("I took it"), true).performClick()
        val key = DoseIds.scheduled(id, LocalDate.of(2026, 11, 7))
        until { runBlocking { rig.med.doses() }.any { it.id == key && it.status == DoseStatus.TAKEN } }
        assertThat(shown(MED_MARK_DONE_TAG)).isFalse()
    }

    @Test
    fun `BUG-209 the hero's site chip opens History`() {
        takenRight(medication())
        var opened = 0
        compose.setContent {
            app.kalil.ui.theme.KalilTheme {
                MedAreaHost(
                    onBack = {},
                    onOpenChanges = {},
                    onOpenHistory = { opened++ },
                    viewModel = rig.areaVm,
                    modules = rig.modulesVm,
                    feelVm = rig.feelVm,
                    formVm = rig.formVm,
                )
            }
        }
        until { shown(MED_HERO_SITE_CHIP_TAG) }
        click(MED_HERO_SITE_CHIP_TAG)
        until { opened == 1 }
    }

    @Test
    fun `BUG-210 undoing a mark says Mark removed - never Removed again with nothing after it`() {
        medication(weekday = 6, minute = 13 * 60 + 30)
        compose.setContent { rig.MedAreaHost() }
        until { rig.areaVm.ui.value.hero?.state?.kind == HeroKind.DUE }
        compose.onNode(hasText("I took it"), true).performClick()
        until { shown(MED_MARK_DONE_TAG) }
        click(MED_MARK_DONE_TAG)
        until { runBlocking { rig.med.doses() }.isNotEmpty() && textShown("Undo") }
        compose.waitForIdle()
        compose.onNode(hasText("Undo"), true).performClick()
        until { runBlocking { rig.med.doses() }.isEmpty() && textShown("Mark removed") }
        assertThat(textShown("Removed again")).isFalse()
    }
}
