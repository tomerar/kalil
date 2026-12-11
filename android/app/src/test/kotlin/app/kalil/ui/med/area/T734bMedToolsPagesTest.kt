package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.med.MedDraft
import app.kalil.ui.eventually
import app.kalil.ui.med.MedSummaryRequest
import app.kalil.ui.navigation.MedTarget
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
 * 016 T734b (FR-MA94 rows 5–8, FR-MA96, FR-MA97, gaps G-6 / G-13): Tools' own pages — tasks with edit and delete, the
 * summary (from the row, a notification target and a request while open), „התרופות שלי“ (end with one question and
 * undo, order, the dose count typed one character at a time) and „תזכורות“, on the real view model and repository.
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T734bMedToolsPagesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() {
        MedSummaryRequest.pending.value = false
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun textShown(text: String) =
        compose.onAllNodes(hasText(text, substring = true), true).fetchSemanticsNodes().isNotEmpty()

    private fun click(tag: String) {
        scrollTo(tag)
        compose.onNode(hasTestTag(tag), true).performClick()
    }

    private fun scrollTo(tag: String) = until {
        shown(tag) ||
            runCatching {
                compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                    .performScrollToNode(hasTestTag(tag))
            }.isSuccess
    }

    /** The group the change bar shows now (null = none). */
    private fun barGroup(): String? = rig.bar.state.value?.group?.groupId

    /**
     * Undo the write made after [before] was read: wait for the bar to show that write's own group first — under load
     * the bar can still show the previous change, and its Undo would revert that one instead.
     */
    private fun undo(before: String?) {
        until {
            barGroup().let { it != null && it != before } &&
                compose.onAllNodes(hasText("Undo"), true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onNode(hasText("Undo"), true).performClick()
    }

    private fun medication(name: String = "Example injection", weekly: Boolean = true): String = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        rig.local.markMedAreaNewSeen()
        rig.med.saveMedication(
            MedDraft(
                name,
                if (weekly) MedForm.INJECTION else MedForm.PILL,
                if (weekly) MedSchedule.WEEKLY else MedSchedule.DAILY,
                if (weekly) 4 else null,
                if (weekly) 18 * 60 else 8 * 60,
                "2.5 mg",
                startDay = "2026-10-15",
            ),
        )
        rig.med.medications().single { it.name == name }.id
    }

    private fun show(target: String? = null) {
        compose.setContent { rig.MedTools(target = target) }
        until { rig.toolsVm.ui.value.loaded }
    }

    private fun meds() = runBlocking { rig.med.medications() }

    @Test
    fun `FR-MA94 row 5 tasks - add, tap to change the same task, delete with undo from the bar`() {
        medication()
        show(MedTarget.TOOLS_TASKS.name)
        click("task_kind_${MedTaskKind.entries.first().name}")
        "Lab".forEach { compose.onNode(hasTestTag("task_title"), true).performTextInput("$it") }
        click("task_save")
        until { runBlocking { rig.med.tasks() }.size == 1 }
        val id = runBlocking { rig.med.tasks() }.single().id
        // Tap the task: the editor opens filled in; the change keeps the same row.
        until { shown("task_row_$id") && textShown("Lab") }
        compose.waitForIdle()
        compose.onNode(hasText("Lab", substring = true), true).performClick()
        until { shown("task_editor") && textShown("Change ·") }
        compose.onNode(hasTestTag("task_title"), true).performTextReplacement("")
        "Clinic".forEach { compose.onNode(hasTestTag("task_title"), true).performTextInput("$it") }
        click("task_save")
        until { runBlocking { rig.med.tasks() }.singleOrNull()?.title == "Clinic" }
        assertThat(runBlocking { rig.med.tasks() }.single().id).isEqualTo(id)
        // Delete: a tombstone, and Undo in the area's bar brings it back.
        until { shown("task_row_$id") && textShown("Clinic") }
        compose.waitForIdle()
        compose.onNode(hasText("Clinic", substring = true), true).performClick()
        val beforeDelete = barGroup()
        click("task_delete")
        until { runBlocking { rig.med.tasks() }.isEmpty() }
        assertThat(runBlocking { rig.t.db.medTaskDao().get(id) }!!.deletedAt).isNotNull()
        undo(beforeDelete)
        until { runBlocking { rig.med.tasks() }.singleOrNull()?.id == id }
    }

    @Test
    fun `FR-MA94 row 6 and FR-MA96 - the summary from the row, from a target, and from a request while open`() {
        medication()
        show()
        click(toolsRowTag(ToolsRow.SUMMARY))
        until { textShown("summary stand-in") }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        until { shown(toolsRowTag(ToolsRow.HISTORY)) }
        // A task reminder's „הכן סיכום“ while Tools is already open.
        MedSummaryRequest.pending.value = true
        until { textShown("summary stand-in") && !MedSummaryRequest.pending.value }
    }

    @Test
    fun `FR-MA94 row 6 - a TOOLS_SUMMARY target opens the summary, Back goes to the list`() {
        medication()
        show(MedTarget.TOOLS_SUMMARY.name)
        until { textShown("summary stand-in") }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        until { shown(toolsRowTag(ToolsRow.MEDS)) }
    }

    @Test
    fun `FR-MA97 ending asks once, keeps the records, moves to Ended, and Undo brings it back`() {
        val id = medication()
        show()
        click(toolsRowTag(ToolsRow.MEDS))
        click(medEndTag(id))
        until { textShown("? Your records are kept.") && textShown("End \u2068Example injection") }
        assertThat(meds().single().endedDay).isNull() // nothing yet: the question first
        val beforeEnd = barGroup()
        click(MED_END_YES_TAG)
        until { meds().single().endedDay != null }
        until { shown(medEndedTag(id)) && !shown(medCardTag(id)) }
        undo(beforeEnd)
        until { meds().single().endedDay == null }
        until { shown(medCardTag(id)) }
    }

    @Test
    fun `FR-MA94 row 7 order - move the second up, the first cannot move up, the area order follows`() {
        val a = medication("Example injection")
        val b = medication("Sample tablet", weekly = false)
        show()
        click(toolsRowTag(ToolsRow.MEDS))
        until { rig.toolsVm.ui.value.active.map { it.id } == listOf(a, b) }
        until { shown(medMoveTag(b, up = true)) }
        assertThat(
            compose.onNode(hasTestTag(medMoveTag(a, up = true)), true).fetchSemanticsNode().config
                .contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled),
        ).isTrue()
        val beforeMove = barGroup()
        click(medMoveTag(b, up = true))
        until { rig.toolsVm.ui.value.active.map { it.id } == listOf(b, a) }
        undo(beforeMove)
        until { rig.toolsVm.ui.value.active.map { it.id } == listOf(a, b) }
    }

    @Test
    fun `FR-MA63 the dose count - typed one character at a time, the line shows, stop counting`() {
        val id = medication()
        show()
        click(toolsRowTag(ToolsRow.MEDS))
        click(medCountTag(id))
        until { shown(MED_SUPPLY_SHEET_TAG) }
        "4".forEach { compose.onNode(hasTestTag(MED_SUPPLY_PER_TAG), true).performTextInput("$it") }
        "2x".forEach { compose.onNode(hasTestTag(MED_SUPPLY_NOW_TAG), true).performTextInput("$it") } // x is dropped
        click(MED_SUPPLY_SAVE_TAG)
        until { meds().single().supplyPerPack == 4 && meds().single().supplyCount == 2 }
        until { textShown("2 doses left in the pen") }
        click(medCountTag(id))
        click(MED_SUPPLY_STOP_TAG)
        until { meds().single().supplyPerPack == null }
    }

    @Test
    fun `FR-MA94 row 8 reminders - dose and evening switches, the follow-up rule, Change opens the form`() {
        val id = medication()
        show()
        click(toolsRowTag(ToolsRow.REMINDERS))
        until { shown(medReminderTag(id)) }
        assertThat(textShown("one more reminder comes 2 hours later")).isTrue()
        assertThat(textShown("At 18:00")).isTrue()
        compose.onNode(hasTestTag(medDoseSwitchTag(id)) and isToggleable(), true).performClick()
        until { !meds().single().reminderOn }
        compose.onNode(hasTestTag(medEveSwitchTag(id)) and isToggleable(), true).performClick()
        until { !meds().single().eveOn }
        until { !shown(medEveTimeTag(id)) }
        click(medTimeChangeTag(id))
        until { textShown("form stand-in $id") }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        until { shown(medReminderTag(id)) } // the form returns to Reminders, not the list
    }

    @Test
    fun `FR-MA94 row 8 - a daily pill has no evening notice, a medication without a time says so`() {
        medication("Sample tablet", weekly = false)
        runBlocking {
            rig.med.saveMedication(MedDraft("As needed", MedForm.PILL, MedSchedule.NONE, null, null, "1 tablet"))
        }
        val pill = meds().single { it.name == "Sample tablet" }
        val none = meds().single { it.name == "As needed" }
        show()
        click(toolsRowTag(ToolsRow.REMINDERS))
        until { shown(medReminderTag(pill.id)) && shown(medReminderTag(none.id)) }
        assertThat(shown(medDoseSwitchTag(pill.id))).isTrue()
        assertThat(shown(medEveSwitchTag(pill.id))).isFalse()
        assertThat(textShown("No set time")).isTrue()
    }

    @Test
    fun `repository - a move at either end, an unchanged reminder and a missing task write nothing`() {
        val a = medication("Example injection")
        val b = medication("Sample tablet", weekly = false)
        runBlocking {
            val before = rig.t.db.changeJournalDao().count()
            rig.med.moveMedication(a, up = true)
            rig.med.moveMedication(b, up = false)
            val m = rig.med.medications().single { it.id == a }
            rig.med.setReminders(a, m.reminderOn, m.eveOn, m.eveMin)
            rig.med.deleteTask("no-such-task")
            assertThat(rig.t.db.changeJournalDao().count()).isEqualTo(before)
        }
    }
}
