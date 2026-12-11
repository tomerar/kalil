package app.kalil.ui.med.area

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MarkTime
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.WhenChip
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.ui.eventually
import app.kalil.ui.navigation.MedTarget
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 016 T736 (QA F92 B1, F96 B1 / G2 / G3 / I1; reviews R-2, R-6, D16-04): on the real view models and repository —
 * notifications off at the system level, the counters at the limit, a History answer at a chosen time with the floor
 * after the previous mark, „קניתי עט“ in the bar and its undo, a rotation in the middle of the form, and the task
 * title's limit. TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T736ToolsCasesTest {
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

    private fun type(tag: String, text: String) {
        scrollTo(tag)
        text.forEach { compose.onNode(hasTestTag(tag), true).performTextInput("$it") }
    }

    private fun value(tag: String): String =
        compose.onNode(hasTestTag(tag), true).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun colourOf(node: androidx.compose.ui.semantics.SemanticsNode): Color {
        val layout = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
        return layout.first().layoutInput.style.color
    }

    private fun barGroup(): String? = rig.bar.state.value?.group?.groupId

    private fun undo(before: String?) {
        until {
            barGroup().let { it != null && it != before } &&
                compose.onAllNodes(hasText("Undo"), true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onNode(hasText("Undo"), true).performClick()
    }

    private fun enable() = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        rig.local.markMedAreaNewSeen()
    }

    private fun medication(perPack: Int? = null, left: Int? = null): String = runBlocking {
        enable()
        rig.med.saveMedication(
            MedDraft(
                "Example injection",
                MedForm.INJECTION,
                MedSchedule.WEEKLY,
                4,
                18 * 60,
                "2.5 mg",
                startDay = "2026-10-15",
                supplyPerPack = perPack,
                supplyLeft = left,
            ),
        )
        rig.med.medications().single().id
    }

    private fun tools(target: String? = null) {
        compose.setContent { rig.MedTools(target = target) }
        until { rig.toolsVm.ui.value.loaded }
    }

    @Test
    fun `F92_B1 notifications off at the system level - the area line and the Reminders line, nothing crashes`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        medication()
        tools()
        click(toolsRowTag(ToolsRow.REMINDERS))
        until { shown(MED_NOTIF_OFF_TAG) }
        until { textShown("Turn on") }
        val dose = app.kalil.core.notify.AlarmChannel.MED_DOSE
        assertThat(app.kalil.notify.NotifyAccess.allowed(context, dose)).isFalse()
    }

    @Test
    fun `F96_G2 R-6 an unmarked week answered as taken at a chosen time - the floor follows the previous mark`() {
        val id = medication()
        val zone = rig.t.dayClock.zone()
        tools()
        until { rig.toolsVm.ui.value.history.isNotEmpty() }
        val lines = { rig.toolsVm.ui.value.history.single().weeks.flatMap { it.lines }.associateBy { it.day } }
        val oct22 = lines().getValue(LocalDate.of(2026, 10, 22)).due!!
        // 22.10 marked two days late, on 24.10 12:00 — the next week's mark can't be before it.
        val late = LocalDate.of(2026, 10, 24).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        runBlocking { rig.med.answerDue(id, oct22, DoseStatus.TAKEN, takenAt = late) }
        until { lines()[LocalDate.of(2026, 10, 22)]?.mark != null }
        val line = lines().getValue(LocalDate.of(2026, 10, 29))
        val med = rig.toolsVm.ui.value.history.single().med
        val sheet = rig.toolsVm.ui.value.sheetFor(med, line)
        assertThat(sheet.floor).isEqualTo(MarkTime.floor(sheet.target, late))
        assertThat(sheet.floor).isGreaterThan(sheet.target.at - MarkTime.WEEK_BACK_DAYS * 86_400_000L)
        val nextBefore = rig.toolsVm.ui.value.history.single().weeks.first().lines.first().due
        click(toolsRowTag(ToolsRow.HISTORY))
        val key = DoseIds.scheduled(id, LocalDate.of(2026, 10, 29))
        click(historyLineTag(key))
        until { shown(MED_HIST_EDIT_TAG) }
        click(MED_HIST_TAKEN_TAG)
        until { shown(MED_MARK_DONE_TAG) }
        click(whenTag(WhenChip.DUE_DAY)) // the time he chose: the due day's own time
        click(MED_MARK_DONE_TAG)
        until { runBlocking { rig.med.doses() }.any { it.id == key && it.status == DoseStatus.TAKEN } }
        assertThat(runBlocking { rig.med.doses() }.single { it.id == key }.takenAt).isEqualTo(line.due!!.at)
        assertThat(rig.toolsVm.ui.value.history.single().weeks.first().lines.first().due).isEqualTo(nextBefore)
    }

    @Test
    fun `F96_G3 R-2 I bought a pen at 1 left with 4 per pen - 5, the bar says added 4, undo - 1`() {
        val id = medication(perPack = 4, left = 2)
        rig.t.advance(60_000)
        runBlocking { rig.med.logExtra(id, rig.t.clock.millis(), null) }
        val left = { runBlocking { rig.med.supplyLeft(rig.med.medications().single()) } }
        assertThat(left()).isEqualTo(1)
        tools()
        val before = barGroup()
        rig.t.advance(60_000) // the pen is bought a minute after that dose
        runBlocking { rig.med.boughtPack(id) }
        assertThat(left()).isEqualTo(5)
        // R-2: what the pen added (5 − 1), never 5 − the stored 2.
        until { textShown("Added 4 doses · now 5") }
        undo(before)
        until { left() == 1 }
    }

    @Test
    fun `R-2 a typed count is a correction - I have 3 doses now, never Added`() {
        val id = medication(perPack = 4, left = 1)
        tools()
        val before = barGroup()
        runBlocking { rig.med.setSupply(id, 4, 3) }
        until { barGroup() != before && textShown("I have 3 doses now") }
        assertThat(textShown("Added")).isFalse()
    }

    @Test
    fun `F96_B1 the counters turn to the error colour at the limit - name 60, typed one character at a time`() {
        enable()
        compose.setContent { rig.MedForm(null) }
        until { rig.formVm.ui.value.loaded }
        type(MED_FORM_NAME_TAG, "n".repeat(MedicationRepository.NAME_MAX - 1))
        val counter = "${MED_FORM_NAME_TAG}_counter"
        until { textShown("59/60") }
        val calm = colourOf(compose.onNode(hasTestTag(counter), true).fetchSemanticsNode())
        type(MED_FORM_NAME_TAG, "nn")
        assertThat(value(MED_FORM_NAME_TAG)).hasLength(MedicationRepository.NAME_MAX)
        until { textShown("60/60") && textShown("That's the maximum") }
        val atMax = colourOf(compose.onNode(hasTestTag(counter), true).fetchSemanticsNode())
        val error = colourOf(compose.onNode(hasText("That's the maximum"), true).fetchSemanticsNode())
        assertThat(atMax).isEqualTo(error)
        assertThat(atMax).isNotEqualTo(calm)
    }

    @Test
    fun `F96_I1 a rotation in the middle of the 3-step form keeps the step and the fields`() {
        enable()
        val restore = StateRestorationTester(compose)
        restore.setContent { rig.MedForm(null) }
        until { rig.formVm.ui.value.loaded }
        type(MED_FORM_NAME_TAG, "Example")
        click(MED_FORM_NEXT_TAG)
        until { textShown("Step 2") }
        restore.emulateSavedInstanceStateRestore()
        until { textShown("Step 2") }
        click(MED_FORM_BACK_TAG)
        until { shown(MED_FORM_NAME_TAG) }
        assertThat(value(MED_FORM_NAME_TAG)).isEqualTo("Example")
    }

    @Test
    fun `D16-04 a task title stops at 60 with its counter, typed one character at a time`() {
        medication()
        tools(MedTarget.TOOLS_TASKS.name)
        click("task_kind_${MedTaskKind.entries.first().name}")
        type("task_title", "t".repeat(62))
        assertThat(value("task_title")).hasLength(60)
        until { textShown("60/60") && textShown("That's the maximum") }
    }
}
