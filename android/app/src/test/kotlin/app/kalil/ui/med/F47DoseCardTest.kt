package app.kalil.ui.med

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseSchedule
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedDoseEntity
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
import app.kalil.med.plan
import app.kalil.ui.clickOnScreen
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * 009 T568 (FR-RX12, RX13, RX18, RX19; NC-8 (a), A-11; P10 budgets): Today's medication card on the real Today screen.
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only („Example injection“, „Sample tablet“).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F47DoseCardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val hour = 60 * 60_000L

    @After fun close() = rig.close()

    // 30 s: on GitHub's 2-core runner F47_I2's recreation + process death passed 10 s once (PR #30); it is a ceiling.
    private fun until(check: () -> Boolean) =
        compose.eventually(timeoutMs = 30_000) { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun textShown(text: String) =
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    /** 011 D11-04: the area card reads as one node — its summary is in the card's description. */
    private fun cardSays(text: String) = compose.onAllNodes(
        androidx.compose.ui.test.hasContentDescription(text, substring = true),
        true,
    ).fetchSemanticsNodes().isNotEmpty()

    /** Today's list scrolled to the card (it sits under the next step). */
    private fun card(tag: String = "med_card") = until {
        runCatching {
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
        }.isSuccess &&
            shown(tag)
    }

    private fun medication(
        name: String = "Example injection",
        form: MedForm = MedForm.INJECTION,
        schedule: MedSchedule = MedSchedule.WEEKLY,
        minute: Int = 11 * 60,
        leaflet: String? = null,
    ): String = runBlocking {
        rig.med.setEnabled(true)
        val draft = MedDraft(name, form, schedule, 6.takeIf { schedule == MedSchedule.WEEKLY }, minute, "as prescribed")
        (rig.med.saveMedication(draft.copy(leafletUrl = leaflet)) as MedSave.Saved).id
    }

    private fun rows(): List<MedDoseEntity> = runBlocking { rig.med.doses() }

    private fun show() {
        rig.withMed = true
        compose.setContent { rig.Today() }
        until { rig.screenLoaded() } // B41: tap once the screen is in
    }

    @Test
    fun `F47_G1 budget 2 - Taken opens the site sheet with the suggestion, the line with Next, Undo in the bar`() {
        // 011 D11-04 (function table): the site chips moved from the card into a sheet — 1 → 2 taps.
        val id = medication()
        show()
        card()
        until { cardSays("Today · ") && cardSays("Example injection") }
        with(rig) { compose.onNodeWithTag("med_taken_$id").tap() } // tap 1: the sheet
        until { textShown("Suggested: Abdomen right (not used yet)") }
        with(rig) { compose.onNodeWithTag("med_sheet_taken").tap() } // tap 2
        until { rows().size == 1 }
        val row = rows().single()
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(row.site).isEqualTo(InjectionSite.ABDOMEN_R)
        assertThat(rig.taps).isEqualTo(2)
        // The card says „נלקח 13:00 · הבא: שבת“ (next week's Saturday) — with no „בטל“ of its own.
        until { cardSays("Taken 13:00") && cardSays("Next: Saturday") }
        assertThat(shown("med_undo_$id")).isFalse()
        // 011 T605 / D11-04: the change bar says it (the medication's name only, D-80); its „בטל“ undoes it: no row,
        // the card is due again (F47 R1).
        // 016 A-1 (on purpose): Today's bar no longer carries a medication change; the same group's „בטל“ is the
        // area's bar (the frame shows MED groups only inside MedDest).
        compose.waitForIdle()
        assertThat(shown(app.kalil.ui.changes.CHANGE_BAR_TAG)).isFalse()
        rig.bar.medAreaShown(true)
        until { shown(app.kalil.ui.changes.CHANGE_BAR_TAG) && rig.barOnNewest() } // B41: the dose's own bar
        rig.bar.act()
        until { rows().isEmpty() }
        until { shown("med_taken_$id") }
    }

    @Test
    fun `F47_G3 budget 2 plus 1 - another site in the sheet, then Taken, saves that site`() {
        val id = medication()
        show()
        card()
        with(rig) { compose.onNodeWithTag("med_taken_$id").tap() }
        until { shown("med_site_THIGH_L") }
        with(rig) {
            compose.onNodeWithTag("med_site_THIGH_L").tap() // +1
            compose.onNodeWithTag("med_sheet_taken").tap()
        }
        until { rows().size == 1 }
        assertThat(rows().single().site).isEqualTo(InjectionSite.THIGH_L)
        assertThat(rig.taps).isEqualTo(3)
        // A-12: arms are off by default — never offered.
        assertThat(shown("med_site_ARM_R")).isFalse()
    }

    @Test
    fun `F47_B1 a second Taken for the same due is refused with the already-marked line - one row`() {
        val id = medication()
        show()
        card()
        until { shown("med_taken_$id") }
        val due = runBlocking {
            val m = rig.med.medications().single()
            DoseSchedule.dueOn(m.plan(), java.time.LocalDate.of(2026, 11, 7), rig.t.dayClock.zone(), 4)!!
        }
        // The notification answered first (another writer), then the card's view model tries again.
        runBlocking { rig.med.answer(due.medicationId, due.date, due.at, DoseStatus.TAKEN) }
        until { rows().size == 1 }
        rig.medVm.answer(due, DoseStatus.TAKEN)
        until { textShown("Already marked at 13:00") }
        assertThat(rows()).hasSize(1)
    }

    @Test
    fun `F47_B3 budget 2 - an unmarked dose, I took it at the due time - and the leaflet line, no numbers`() {
        val id = medication(minute = 8 * 60, leaflet = "example.org/leaflet")
        show()
        card()
        until { cardSays("from today isn't marked yet") }
        with(rig) {
            compose.onNodeWithTag("med_took_$id").tap() // tap 1: the sheet
            until { shown("med_when_DUE") }
            compose.onNodeWithText("Your medicine's leaflet says what to do", substring = true).assertExists()
            compose.onNodeWithText("Open the leaflet").assertExists()
            compose.onNodeWithTag("med_when_DUE").tap() // tap 2: the due time, the default
        }
        until { rows().size == 1 }
        val row = rows().single()
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(row.takenAt).isEqualTo(rig.t.clock.millis() - 5 * hour) // 08:00, the due time
        assertThat(row.site).isEqualTo(InjectionSite.ABDOMEN_R)
        assertThat(rig.taps).isEqualTo(2)
    }

    @Test
    fun `F47_B3 I did not take it - two taps, SKIPPED, the card says so without a word of blame`() {
        val id = medication(name = "Sample tablet", form = MedForm.PILL, schedule = MedSchedule.DAILY, minute = 8 * 60)
        show()
        card()
        with(rig) { compose.onNodeWithTag("med_took_$id").tap() } // the sheet (011 D11-04: 1 → 2)
        until { shown("med_didnt_$id") }
        assertThat(shown("med_site_ABDOMEN_R")).isFalse() // a pill: no sites
        with(rig) { compose.onNodeWithTag("med_didnt_$id").tap() }
        until { rows().singleOrNull()?.status == DoseStatus.SKIPPED }
        until { cardSays("Marked: not taken") }
        assertThat(cardSays("missed")).isFalse()
        assertThat(cardSays("Missed")).isFalse()
        assertThat(textShown("missed")).isFalse()
    }

    @Test
    fun `F47_B3 the card leaves after its window - next day the card says when the next dose is (A-11)`() {
        val id = medication(name = "Sample tablet", form = MedForm.PILL)
        show()
        card()
        with(rig) { compose.onNodeWithTag("med_taken_$id").tap() }
        until { cardSays("Taken 13:00") }
        rig.t.advance(24 * hour) // Sunday 13:00
        rig.medVm.refresh()
        // B41: Saturday's line also says „Next: Saturday“ — wait for Sunday's state, not for words both days share.
        until { rig.medVm.state.value.now == rig.t.clock.millis() }
        card()
        until { cardSays("Next: Saturday") }
        assertThat(cardSays("Taken 13:00")).isFalse()
        assertThat(shown("med_taken_$id")).isFalse()
        compose.onNode(hasTestTag("med_card_open"), true).performClick()
        assertThat(rig.medOpened).isEqualTo(1)
    }

    @Test
    fun `F47_I2 rotation and process death - the open question survives, an answer is written once`() {
        val id = medication(minute = 8 * 60)
        rig.withMed = true
        val restore = StateRestorationTester(compose)
        restore.setContent { rig.Today() }
        until { rig.screenLoaded() } // B41: tap once the screen is in
        card()
        until { shown("med_took_$id") }
        compose.onNodeWithTag("med_took_$id").clickOnScreen()
        until { shown("med_when_DUE") }
        restore.emulateSavedInstanceStateRestore()
        card()
        until { shown("med_when_DUE") } // still asking after the recreation
        compose.onNodeWithTag("med_when_DUE").performClick()
        until { rows().size == 1 }
        // A process death: a new view model on the same data — the same answer again is refused, never doubled.
        rig.restartMed()
        compose.waitForIdle() // the new card subscribes to its view model's answers
        // B41: …and has its first state — the snackbar's time is in that state's zone (the placeholder's is the JVM's).
        until { rig.medVm.state.value.on }
        val due = runBlocking {
            DoseSchedule.dueOn(
                rig.med.medications().single().plan(),
                java.time.LocalDate.of(2026, 11, 7),
                rig.t.dayClock.zone(),
                4,
            )!!
        }
        rig.medVm.answer(due, DoseStatus.TAKEN)
        until { textShown("Already marked at 08:00") }
        assertThat(rows()).hasSize(1)
    }

    @Test
    fun `F46_E2 NC-8 the module is not a next step - Today's NextAction and the widget code are unchanged`() {
        show()
        until { rig.vm.state.value.day.isNotEmpty() }
        val before = rig.vm.state.value.nextAction
        medication()
        card()
        val after = runBlocking { rig.vm.state.first { it.day.isNotEmpty() } }.nextAction
        assertThat(after).isEqualTo(before)
        // Widgets never read the module (SC-RX1, FR-RX07).
        val widgets = File("src/main/kotlin/app/kalil/widget").walkTopDown().filter { it.isFile }.toList()
        assertThat(widgets).isNotEmpty()
        widgets.forEach { f ->
            val text = f.readText()
            listOf("app.kalil.med", "medDose", "medicationDao", "MedCard").forEach {
                assertThat(text).doesNotContain(it)
            }
        }
    }

    @Test
    fun `F46_B1 module off - no card on Today even with medication rows (P13)`() {
        medication()
        runBlocking { rig.med.setEnabled(false) }
        show()
        until { rig.vm.state.value.day.isNotEmpty() }
        compose.waitForIdle()
        assertThat(shown("med_card")).isFalse()
    }
}
