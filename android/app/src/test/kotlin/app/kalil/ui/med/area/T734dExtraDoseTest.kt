package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedDoseEntity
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

/**
 * 016 T734d (FR-MA12, FR-MA46; replaces the 1.9.6 place's „רשום מנה“ and ⋮ „מנה נוספת“): an as-needed row's „רשום
 * מנה“ and the area's ⋮ › „מנה נוספת“ open the mark sheet for a dose with no due — „סיום“ writes one TAKEN row,
 * journaled (Undo in the bar), and a scheduled due stays open. TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented
 * names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T734dExtraDoseTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun textShown(text: String) =
        compose.onAllNodes(hasText(text, substring = true), true).fetchSemanticsNodes().isNotEmpty()

    private fun click(tag: String) {
        until { shown(tag) }
        compose.onNode(hasTestTag(tag), true).also { runCatching { it.performScrollTo() } }.performClick()
    }

    private fun doses(): List<MedDoseEntity> = runBlocking { rig.med.doses() }

    private fun save(draft: MedDraft): String = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        rig.local.markMedAreaNewSeen()
        rig.med.saveMedication(draft)
        rig.med.medications().single { it.name == draft.name }.id
    }

    private fun show() {
        compose.setContent { rig.MedAreaHost() }
        until { rig.areaVm.ui.value.loaded }
    }

    private fun undo(before: String?) {
        until { rig.bar.state.value?.group?.groupId.let { it != null && it != before } }
        compose.waitForIdle()
        compose.onNode(hasText("Undo"), true).performClick()
    }

    @Test
    fun `FR-MA12 an as-needed row - Log a dose opens the sheet, Done writes one taken dose, Undo removes it`() {
        val id = save(MedDraft("Example drops", MedForm.PILL, MedSchedule.NONE, null, null, "2 drops"))
        show()
        until { textShown("Log a dose") }
        compose.onNode(hasText("Log a dose"), true).also { runCatching { it.performScrollTo() } }.performClick()
        until { shown(MED_MARK_SHEET_TAG) }
        assertThat(textShown("Only if your doctor told you to.")).isFalse() // no schedule: nothing extra about it
        val before = rig.bar.state.value?.group?.groupId
        click(MED_MARK_DONE_TAG)
        until { doses().size == 1 }
        val d = doses().single()
        assertThat(d.medicationId).isEqualTo(id)
        assertThat(d.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(d.dueAt).isNull()
        assertThat(d.doseText).isEqualTo("2 drops")
        undo(before)
        until { doses().isEmpty() }
    }

    @Test
    fun `F93_R1 FR-MA12 FR-MA46 the menu's extra dose - the doctor line, one taken dose, the week's due stays open`() {
        val id = save(
            MedDraft(
                "Example injection",
                MedForm.INJECTION,
                MedSchedule.WEEKLY,
                4,
                18 * 60,
                "2.5 mg",
                startDay = "2026-10-15",
            ),
        )
        show()
        click(MED_MENU_TAG)
        click("med_menu_extra")
        until { shown(MED_MARK_SHEET_TAG) }
        until { textShown("Log an extra dose") && textShown("Only if your doctor told you to.") }
        click(MED_MARK_DONE_TAG)
        until { doses().size == 1 }
        assertThat(doses().single().medicationId).isEqualTo(id)
        assertThat(doses().single().dueAt).isNull()
        // FR-MA46: an extra never answers a due — Thursday's dose is still asked about.
        until { rig.areaVm.ui.value.hero?.state?.kind != null }
        assertThat(rig.areaVm.ui.value.hero?.state?.kind).isNotEqualTo(app.kalil.core.med.HeroKind.TAKEN)
    }

    @Test
    fun `T734d nothing to answer - an ended medication has no extra sheet`() {
        val id = save(MedDraft("Example drops", MedForm.PILL, MedSchedule.NONE, null, null, "2 drops"))
        show()
        until { rig.areaVm.extraSheet(id) != null }
        runBlocking { rig.med.endMedication(id) }
        until { rig.areaVm.extraSheet(id) == null }
    }

    @Test
    fun `F47_U1 TalkBack - a row's mark names its medication, an as-needed row says Log a dose`() {
        // The weekly one is the hero (FR-MA34); the daily tablet and the drops are rows.
        save(
            MedDraft(
                "Example injection",
                MedForm.INJECTION,
                MedSchedule.WEEKLY,
                4,
                18 * 60,
                "2.5 mg",
                startDay = "2026-10-15",
            ),
        )
        save(MedDraft("Example tablet", MedForm.PILL, MedSchedule.DAILY, null, 20 * 60, "1 tablet"))
        val drops = save(MedDraft("Example drops", MedForm.PILL, MedSchedule.NONE, null, null, "2 drops"))
        show()
        until {
            compose.onAllNodes(
                androidx.compose.ui.test.hasContentDescription("Example tablet", substring = true) and
                    androidx.compose.ui.test.hasContentDescription("as taken now", substring = true),
                true,
            ).fetchSemanticsNodes().isNotEmpty()
        }
        until { shown(medRowTag(drops)) && textShown("Log a dose") }
    }
}
