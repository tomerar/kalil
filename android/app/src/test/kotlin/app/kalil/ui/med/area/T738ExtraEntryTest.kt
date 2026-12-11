package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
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
import app.kalil.core.med.InjectionSite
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
 * 1.9.8 T738 (the owner's History showed two Thursday entries, „נלקח“ 10:00 and „נוספת“ 12:57).
 * - BUG-211: an extra entry could only be re-timed — History now deletes it („מחק את הרישום“), journaled, with
 *   „הרישום נמחק“ and an Undo that says „הרישום הוחזר“. A scheduled dose is never deleted this way.
 * - BUG-212: the extra-dose sheet says when this week's dose was already recorded, before „סיום“ (the fact only).
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T738ExtraEntryTest {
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

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDate.of(2026, 11, day).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    /** A weekly injection on Thursday 10:00; the module on, its intro and news seen. */
    private fun medication(): String = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        rig.local.markMedAreaNewSeen()
        rig.med.saveMedication(
            MedDraft(
                "Example injection",
                app.kalil.core.med.MedForm.INJECTION,
                MedSchedule.WEEKLY,
                4,
                10 * 60,
                "2.5 mg",
                startDay = "2026-10-15",
            ),
        )
        rig.med.medications().single().id
    }

    /** The owner's Thursday: the dose answered at 10:00, then an extra entry at 12:57 — both belly, left. */
    private fun twoEntries(id: String): Pair<String, String> = runBlocking {
        rig.med.answerDue(
            id,
            DueDose(id, LocalDate.of(2026, 11, 5), at(5, 10)),
            DoseStatus.TAKEN,
            takenAt = at(5, 10),
            site = InjectionSite.ABDOMEN_L,
        )
        rig.med.logExtra(id, at(5, 12, 57), InjectionSite.ABDOMEN_L, id = "extra-1")
        DoseIds.scheduled(id, LocalDate.of(2026, 11, 5)) to "extra-1"
    }

    private fun live() = runBlocking { rig.med.doses() }.filter { it.deletedAt == null }

    private fun historyEdit(key: String) {
        compose.setContent { rig.MedTools(target = MED_TOOLS_HISTORY) }
        until { rig.toolsVm.ui.value.history.isNotEmpty() }
        click(historyLineTag(key))
        until { shown(MED_HIST_EDIT_TAG) }
    }

    @Test
    fun `BUG-211 an extra entry is deleted from History - only that row, the bar says so, Undo brings it back`() {
        val (scheduled, extra) = twoEntries(medication())
        historyEdit(extra)
        click(MED_HIST_REMOVE_TAG)
        until { live().map { it.id } == listOf(scheduled) }
        until { textShown("Entry deleted") }
        assertThat(live().single().takenAt).isEqualTo(at(5, 10))
        compose.onNode(hasText("Undo"), true).performClick()
        until { live().map { it.id }.toSet() == setOf(scheduled, extra) && textShown("Entry back") }
        assertThat(live().single { it.id == extra }.takenAt).isEqualTo(at(5, 12, 57))
    }

    @Test
    fun `BUG-211 a scheduled dose offers no delete and the repository refuses to delete it`() {
        val (scheduled, _) = twoEntries(medication())
        historyEdit(scheduled)
        assertThat(shown(MED_HIST_REMOVE_TAG)).isFalse()
        runBlocking { rig.med.removeExtraDose(scheduled) }
        assertThat(live().map { it.id }).contains(scheduled)
    }

    @Test
    fun `BUG-212 the extra sheet says when this week's dose was recorded - and says nothing in a week without one`() {
        val id = medication()
        val sheet = androidx.compose.runtime.mutableStateOf<MarkSheetUi?>(null)
        compose.setContent {
            val open = sheet.value
            if (open == null) {
                rig.MedAreaHost()
            } else {
                app.kalil.ui.theme.KalilTheme { MarkSheetContent(open, at(7, 13), zone) { _, _ -> } }
            }
        }
        until { rig.areaVm.ui.value.hero != null }
        assertThat(rig.areaVm.extraSheet(id)!!.weekTakenAt).isNull()
        twoEntries(id)
        until { rig.areaVm.extraSheet(id)?.weekTakenAt != null }
        assertThat(rig.areaVm.extraSheet(id)!!.weekTakenAt).isEqualTo(at(5, 12, 57))
        sheet.value = rig.areaVm.extraSheet(id)
        until { shown(MED_EXTRA_WEEK_LINE_TAG) }
        assertThat(textShown("This week's dose is already recorded")).isTrue()
    }
}
