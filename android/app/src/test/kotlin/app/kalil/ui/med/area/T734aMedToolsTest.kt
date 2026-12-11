package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HistoryLineKind
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.Severity
import app.kalil.core.med.SitesOff
import app.kalil.core.med.Symptom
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

/**
 * 016 T734a (FR-MA94 rows 1–4, FR-MA95, G-20): Tools — the eight rows, History by week with its corrections, the
 * sites, the symptoms table with a day's edit and the hunger weeks, on the real view model and repository. TestDb:
 * Saturday 2026-11-07 13:00 Bangkok; a weekly injection on Thursdays 18:00 from 15.10. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T734aMedToolsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val today = LocalDate.of(2026, 11, 7)

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun textShown(text: String) =
        compose.onAllNodes(hasText(text, substring = true), true).fetchSemanticsNodes().isNotEmpty()

    private fun medication(): String = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        rig.local.markMedAreaNewSeen()
        rig.med.saveMedication(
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
        rig.med.medications().single().id
    }

    private fun show() {
        compose.setContent { rig.MedTools() }
        until { rig.toolsVm.ui.value.loaded }
    }

    /** The area's change bar „בטל“ (A-1: Tools is inside the area). */
    private fun undo() {
        until { compose.onAllNodes(hasText("Undo"), true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Undo"), true).performClick()
    }

    private fun lines() = rig.toolsVm.ui.value.history.single().weeks.flatMap { it.lines }

    private fun scrollTo(tag: String) = until {
        runCatching {
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
        }.isSuccess
    }

    /** 15.10 taken, 22.10 not taken (both answered through the area's write), 29.10 unmarked, 5.11 still open. */
    private fun fourWeeks(id: String) {
        show()
        until { rig.toolsVm.ui.value.history.isNotEmpty() }
        val dues = lines().associateBy { it.day }
        runBlocking {
            val first = dues.getValue(LocalDate.of(2026, 10, 15)).due!!
            rig.med.answerDue(id, first, DoseStatus.TAKEN, takenAt = first.at)
            rig.med.answerDue(id, dues.getValue(LocalDate.of(2026, 10, 22)).due!!, DoseStatus.SKIPPED)
        }
        until { lines().count { it.mark != null } == 2 }
    }

    @Test
    fun `F96_G1 FR-MA94 Tools - eight rows in order, each with its line, History counts what was marked`() {
        val id = medication()
        fourWeeks(id)
        ToolsRow.entries.forEach { row -> scrollTo(toolsRowTag(row)) }
        assertThat(textShown("2 marked")).isTrue()
        listOf(
            "Dose history",
            "Injection sites",
            "Symptoms",
            "Hunger",
            "Medical tasks",
            "Summary for a doctor's visit",
            "My medications",
            "Reminders",
        ).forEach { assertThat(textShown(it)).isTrue() }
        // Rows 5–8 open their own pages (T734b).
        compose.onNodeWithTag(toolsRowTag(ToolsRow.TASKS)).performClick()
        until { shown("med_tasks") }
    }

    @Test
    fun `FR-MA94 History - by week newest first, taken, not taken, not marked, still open and an extra`() {
        val id = medication()
        fourWeeks(id)
        runBlocking { rig.med.logExtra(id, rig.t.dayClock.nowMillis() - 86_400_000L, null) }
        until { lines().any { it.kind == HistoryLineKind.EXTRA } }
        val kinds = lines().map { it.day to it.kind }
        assertThat(kinds).containsExactly(
            LocalDate.of(2026, 11, 6) to HistoryLineKind.EXTRA,
            LocalDate.of(2026, 11, 5) to HistoryLineKind.ASKING,
            LocalDate.of(2026, 10, 29) to HistoryLineKind.UNMARKED,
            LocalDate.of(2026, 10, 22) to HistoryLineKind.SKIPPED,
            LocalDate.of(2026, 10, 15) to HistoryLineKind.TAKEN,
        ).inOrder()
        compose.onNodeWithTag(toolsRowTag(ToolsRow.HISTORY)).performClick()
        until { textShown("Week of") }
        listOf("Extra", "Still open", "Not marked", "Not taken", "Taken").forEach { word ->
            until { textShown(word) || runCatching { scrollToText(word) }.isSuccess }
        }
        assertThat(textShown("Week of")).isTrue()
    }

    @Test
    fun `SC-MA2 D9-07 a 1_8 dose note stays readable on its History line`() {
        val id = medication()
        fourWeeks(id)
        val taken = lines().single { it.kind == HistoryLineKind.TAKEN }.mark!!
        runBlocking { rig.med.editDose(taken.id, null, "after breakfast") }
        until { lines().single { it.kind == HistoryLineKind.TAKEN }.mark?.note == "after breakfast" }
        compose.onNodeWithTag(toolsRowTag(ToolsRow.HISTORY)).performClick()
        until { textShown("after breakfast") || runCatching { scrollToText("after breakfast") }.isSuccess }
        until { textShown("after breakfast") }
    }

    private fun scrollToText(text: String) =
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(hasText(text, substring = true))

    @Test
    fun `FR-MA95 an unmarked dose answered from History - one row for that due, journaled, the schedule unmoved`() {
        val id = medication()
        fourWeeks(id)
        val nextBefore = rig.toolsVm.ui.value.history.single().weeks.first().lines.first().due
        compose.onNodeWithTag(toolsRowTag(ToolsRow.HISTORY)).performClick()
        val key = DoseIds.scheduled(id, LocalDate.of(2026, 10, 29))
        scrollTo(historyLineTag(key))
        compose.onNodeWithTag(historyLineTag(key)).performClick()
        until { shown(MED_HIST_EDIT_TAG) }
        compose.onNodeWithTag(MED_HIST_TAKEN_TAG).performClick()
        until { shown(MED_MARK_DONE_TAG) }
        compose.onNodeWithTag(MED_MARK_DONE_TAG).performClick()
        until { runBlocking { rig.med.doses() }.any { it.id == key && it.status == DoseStatus.TAKEN } }
        // The area's bar (A-1) names the past day it changed (copy §C: a mark names its time, not the medication).
        until { shown(app.kalil.ui.changes.CHANGE_BAR_TAG) && textShown("Recorded") && textShown("29.10\u2069") }
        // The open due of 5.11 is still the same due: correcting the past never moves the schedule.
        assertThat(rig.toolsVm.ui.value.history.single().weeks.first().lines.first().due).isEqualTo(nextBefore)
        // Undo from the bar takes the answer away again.
        undo()
        until { runBlocking { rig.med.doses() }.none { it.id == key } }
    }

    @Test
    fun `FR-MA95 a taken dose corrected to not taken - the same row, its time and site cleared`() {
        val id = medication()
        fourWeeks(id)
        val key = DoseIds.scheduled(id, LocalDate.of(2026, 10, 15))
        compose.onNodeWithTag(toolsRowTag(ToolsRow.HISTORY)).performClick()
        scrollTo(historyLineTag(key))
        compose.onNodeWithTag(historyLineTag(key)).performClick()
        until { shown(MED_HIST_SKIPPED_TAG) }
        compose.onNodeWithTag(MED_HIST_SKIPPED_TAG).performClick()
        until { runBlocking { rig.med.doses() }.single { it.id == key }.status == DoseStatus.SKIPPED }
        val row = runBlocking { rig.med.doses() }.single { it.id == key }
        assertThat(row.takenAt).isNull()
        assertThat(row.site).isNull()
    }

    @Test
    fun `G-20 a weekday change shows in History in the week it starts`() {
        val id = medication()
        fourWeeks(id)
        runBlocking {
            val m = rig.med.medications().single()
            rig.med.saveMedication(
                MedDraft(m.name, m.form, m.schedule, 1, 9 * 60, m.doseText, startDay = m.startDay),
                id,
            )
        }
        until { rig.toolsVm.ui.value.history.single().weeks.any { it.changes.isNotEmpty() } }
        compose.onNodeWithTag(toolsRowTag(ToolsRow.HISTORY)).performClick()
        scrollTo(MED_HIST_CHANGE_TAG)
        assertThat(textShown("Every Monday at")).isTrue()
    }

    @Test
    fun `FR-MA94 sites - next in the rotation, the last ones with days, arms on, the last site stays on`() {
        val id = medication()
        fourWeeks(id)
        runBlocking {
            val d = rig.med.doses().single { it.status == DoseStatus.TAKEN }
            rig.med.correctDose(d.id, DoseStatus.TAKEN, d.takenAt, InjectionSite.ABDOMEN_R)
        }
        compose.onNodeWithTag(toolsRowTag(ToolsRow.SITES)).performClick()
        until { shown(MED_SITES_SHEET_TAG) }
        assertThat(textShown("Next in the rotation:")).isTrue()
        assertThat(textShown("15.10")).isTrue()
        compose.onNode(hasTestTag(siteSwitchTag(InjectionSite.ARM_R)) and isToggleable(), true).performScrollTo()
        compose.onNode(hasTestTag(siteSwitchTag(InjectionSite.ARM_R)) and isToggleable(), true).performClick()
        until { InjectionSite.ARM_R !in SitesOff.decode(runBlocking { rig.med.medications().single() }.sitesOff) }
        // Turning every site off is refused: one always stays on.
        val med = runBlocking { rig.med.medications().single() }
        InjectionSite.entries.forEach { rig.toolsVm.setSite(med.copy(sitesOff = ""), it, false) }
        compose.waitForIdle()
        assertThat(
            SitesOff.decode(runBlocking { rig.med.medications().single() }.sitesOff).size,
        ).isLessThan(InjectionSite.entries.size)
    }

    @Test
    fun `FR-MA94 symptoms - one dated line a day, a day's edit sets the strength, removes, adds for that day`() {
        medication()
        runBlocking {
            rig.med.logSymptom(Symptom.NAUSEA, Severity.MILD, day = "2026-11-05")
            rig.med.logSymptom(Symptom.FATIGUE, Severity.MODERATE, day = "2026-11-05")
            rig.med.logSymptom(Symptom.CONSTIPATION, Severity.MILD, day = "2026-10-01") // over 28 days: not listed
        }
        show()
        compose.onNodeWithTag(toolsRowTag(ToolsRow.SYMPTOMS)).performClick()
        until { shown(MED_SYMPTOMS_SHEET_TAG) }
        val day = symptomDayTag(LocalDate.of(2026, 11, 5))
        until { shown(day) }
        assertThat(textShown("Nausea (Mild), Fatigue (Moderate)")).isTrue()
        assertThat(shown(symptomDayTag(LocalDate.of(2026, 10, 1)))).isFalse()
        compose.onNodeWithTag(day).performClick()
        until { shown(symptomRemoveTag("se-2026-11-05-NAUSEA")) }
        rig.toolsVm.setSeverity(
            runBlocking { rig.med.sideEffectsSince("2026-11-05") }.single { it.symptom == Symptom.FATIGUE },
            Severity.MILD,
        )
        until {
            runBlocking { rig.med.sideEffectsSince("2026-11-05") }.single { it.symptom == Symptom.FATIGUE }
                .severity == Severity.MILD
        }
        val before = rig.bar.state.value?.group?.groupId
        compose.onNodeWithTag(symptomRemoveTag("se-2026-11-05-NAUSEA")).performClick()
        until { runBlocking { rig.med.sideEffectsSince("2026-11-05") }.none { it.symptom == Symptom.NAUSEA } }
        // Removing is journaled: Undo brings it back (the removal's own group, not the strength change's).
        until { rig.bar.state.value?.group?.groupId.let { it != null && it != before } }
        compose.waitForIdle()
        undo()
        until { runBlocking { rig.med.sideEffectsSince("2026-11-05") }.any { it.symptom == Symptom.NAUSEA } }
        rig.toolsVm.logSymptom(LocalDate.of(2026, 11, 5), Symptom.HEADACHE, Severity.SEVERE, null)
        until { runBlocking { rig.med.sideEffectsSince("2026-11-05") }.any { it.id == "se-2026-11-05-HEADACHE" } }
    }

    @Test
    fun `FR-MA94 a severe stomach pain logged for today in Tools still opens the help card by itself (1_8 FR-RX34)`() {
        medication()
        show()
        compose.onNodeWithTag(toolsRowTag(ToolsRow.SYMPTOMS)).performClick()
        until { shown(MED_SYMPTOMS_SHEET_TAG) }
        rig.toolsVm.logSymptom(today, Symptom.STOMACH_PAIN, Severity.SEVERE, null)
        until { shown(MED_HELP_SHEET_TAG) }
    }

    @Test
    fun `FR-MA94 hunger - weekly averages newest first with the answer count, none says where to answer`() {
        medication()
        show()
        compose.onNodeWithTag(toolsRowTag(ToolsRow.HUNGER)).performClick()
        until { shown(MED_HUNGER_SHEET_TAG) }
        assertThat(textShown("No answers yet.")).isTrue()
        compose.dismissOpenSheet()
        runBlocking {
            listOf("2026-10-25" to 7, "2026-10-26" to 6, "2026-11-01" to 4, "2026-11-02" to 5).forEach { (d, v) ->
                rig.med.saveHunger(d, v)
            }
        }
        until { rig.toolsVm.ui.value.hunger.size == 2 }
        compose.onNodeWithTag(toolsRowTag(ToolsRow.HUNGER)).performClick()
        until { shown(hungerWeekTag(LocalDate.of(2026, 11, 1))) }
        assertThat(textShown("5 on average · 2 answers")).isTrue() // 4.5 half up
        assertThat(textShown("7 on average · 2 answers")).isTrue() // 6.5 half up
    }

    @Test
    fun `P13 module off - Tools has nothing to show`() {
        medication()
        runBlocking { rig.med.setEnabled(false) }
        show()
        assertThat(rig.toolsVm.ui.value.on).isFalse()
        assertThat(rig.toolsVm.ui.value.history).isEmpty()
    }
}
