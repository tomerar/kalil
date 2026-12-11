package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.DoseSchedule
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.Ingredient
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.med.plan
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
 * 016 T734c (FR-MA100…MA106, A-5, A-29): the medication form on the real view model and repository — 3 steps for a new
 * one with the defaults, the ingredient suggested from the name, the mg number, limits that show and stop (typed one
 * character at a time), the edit on one page, the mg backfill question and the A-5 line.
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T734cMedFormTest {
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
                compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                    .performScrollToNode(hasTestTag(tag))
            }.isSuccess
    }

    /** The edit page is long: bring the node on screen (inside its lazy item) before a touch lands on it. */
    private fun onScreen(tag: String) = compose.onNode(hasTestTag(tag), true).also {
        scrollTo(tag)
        runCatching { it.performScrollTo() } // a dialog has nothing to scroll
    }

    private fun click(tag: String) {
        onScreen(tag).performClick()
    }

    private fun type(tag: String, text: String) {
        onScreen(tag)
        text.forEach { compose.onNode(hasTestTag(tag), true).performTextInput("$it") }
    }

    private fun value(tag: String): String =
        compose.onNode(hasTestTag(tag), true).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun selected(tag: String): Boolean {
        val config = compose.onNode(hasTestTag(tag), true).fetchSemanticsNode().config
        return config.getOrElse(SemanticsProperties.Selected) { false } ||
            config.getOrElse(SemanticsProperties.ToggleableState) { ToggleableState.Off } == ToggleableState.On
    }

    private fun meds(): List<MedicationEntity> = runBlocking { rig.med.medications() }

    private fun setUp() = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        rig.local.markMedAreaNewSeen()
    }

    private fun medication(name: String = "Example injection"): String = runBlocking {
        setUp()
        rig.med.saveMedication(
            MedDraft(name, MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "2.5 mg", startDay = "2026-10-15"),
        )
        rig.med.medications().single { it.name == name }.id
    }

    private fun dues(id: String): Map<LocalDate, DueDose> = runBlocking {
        val m = rig.med.medications().single { it.id == id }
        val zone = rig.t.dayClock.zone()
        DoseSchedule.dues(
            m.plan(),
            LocalDate.of(2026, 10, 1).atStartOfDay(zone).toInstant().toEpochMilli(),
            rig.t.dayClock.nowMillis(),
            zone,
            rig.t.dayClock.dayStartHour(),
        ).associateBy { it.date }
    }

    private fun taken(id: String, vararg days: LocalDate) = runBlocking {
        val all = dues(id)
        days.forEach { rig.med.answerDue(id, all.getValue(it), DoseStatus.TAKEN, takenAt = all.getValue(it).at) }
    }

    /** Bumped to open the form again (a fresh page on the same view model). */
    private val opened = androidx.compose.runtime.mutableIntStateOf(0)

    private fun show(id: String? = null) {
        compose.setContent { androidx.compose.runtime.key(opened.intValue) { rig.MedForm(id) } }
        until { rig.formVm.ui.value.loaded }
    }

    @Test
    fun `FR-MA100 FR-MA101 a new medication - three steps, the defaults, the name suggests the ingredient`() {
        setUp()
        show()
        until { shown(MED_FORM_STEP_TAG) && textShown("Step 1 of 3") }
        // „המשך“ with no name stays on step 1 and says what is missing.
        click(MED_FORM_NEXT_TAG)
        until { textShown("Fill in a name") }
        assertThat(textShown("Step 1 of 3")).isTrue()
        type(MED_FORM_NAME_TAG, "Mounjaro")
        until { selected(ingredientTag(Ingredient.TIRZEPATIDE.name)) } // FR-MA102: a suggestion from the name
        assertThat(selected("med_form_form_INJECTION")).isTrue()
        click(MED_FORM_NEXT_TAG)
        until { textShown("Step 2 of 3") }
        // FR-MA101: weekly, today's weekday (Saturday), 09:00, the dose reminder on, the evening one at 20:00.
        assertThat(selected("med_form_sched_WEEKLY")).isTrue()
        assertThat(selected("med_form_day_6")).isTrue()
        assertThat(textShown("09:00")).isTrue()
        scrollTo(MED_FORM_EVE_TIME_TAG)
        assertThat(textShown("20:00")).isTrue()
        // Back keeps what he typed.
        click(MED_FORM_BACK_TAG)
        until { textShown("Step 1 of 3") }
        assertThat(value(MED_FORM_NAME_TAG)).isEqualTo("Mounjaro")
        click(MED_FORM_NEXT_TAG)
        click(MED_FORM_NEXT_TAG)
        until { textShown("Step 3 of 3") }
        click(MED_FORM_SAVE_TAG)
        until { textShown("Fill in a name") } // the dose text is still required (as 1.8)
        assertThat(meds()).isEmpty()
        type(MED_FORM_DOSE_TAG, "2.5 mg")
        type(MED_FORM_MG_TAG, "2,5")
        click(MED_FORM_SAVE_TAG)
        until { meds().size == 1 }
        val m = meds().single()
        assertThat(m.form).isEqualTo(MedForm.INJECTION)
        assertThat(m.schedule).isEqualTo(MedSchedule.WEEKLY)
        assertThat(m.weekday).isEqualTo(6)
        assertThat(m.timeMin).isEqualTo(9 * 60)
        assertThat(m.reminderOn).isTrue()
        assertThat(m.eveOn).isTrue()
        assertThat(m.eveMin).isEqualTo(MedicationEntity.DEFAULT_EVE_MIN)
        assertThat(m.ingredient).isEqualTo(Ingredient.TIRZEPATIDE)
        assertThat(m.doseMg).isEqualTo(2.5)
        assertThat(m.doseText).isEqualTo("2.5 mg")
        // FR-L42 kept: today's 09:00 passed, so the first-dose question follows the save.
        until { rig.formVm.firstDose.value != null && shown("med_first") }
    }

    @Test
    fun `FR-MA102 FR-MA104 his pick wins over the name, and the mg field is only for a listed injection`() {
        setUp()
        show()
        type(MED_FORM_NAME_TAG, "Ozempic")
        until { selected(ingredientTag(Ingredient.SEMAGLUTIDE.name)) }
        click(ingredientTag(""))
        until { selected(ingredientTag("")) }
        type(MED_FORM_NAME_TAG, "x") // „Ozempicx“: his pick stays
        assertThat(selected(ingredientTag(""))).isTrue()
        click(ingredientTag(Ingredient.SEMAGLUTIDE.name))
        click("med_form_form_PILL")
        click(MED_FORM_NEXT_TAG)
        click(MED_FORM_NEXT_TAG)
        until { textShown("Step 3 of 3") }
        assertThat(shown(MED_FORM_MG_TAG)).isFalse() // a pill: no curve, no mg field
        click(MED_FORM_BACK_TAG)
        click(MED_FORM_BACK_TAG)
        click("med_form_form_INJECTION")
        click(MED_FORM_NEXT_TAG)
        click(MED_FORM_NEXT_TAG)
        until { shown(MED_FORM_MG_TAG) }
        // Letters and a second separator are not taken; 0 and 1,000 do not save.
        type(MED_FORM_MG_TAG, "1a0.0.0")
        assertThat(value(MED_FORM_MG_TAG)).isEqualTo("10.00")
        compose.onNode(hasTestTag(MED_FORM_MG_TAG), true).performTextReplacement("1000")
        type(MED_FORM_DOSE_TAG, "as written")
        click(MED_FORM_SAVE_TAG)
        compose.waitForIdle()
        assertThat(meds()).isEmpty()
        compose.onNode(hasTestTag(MED_FORM_MG_TAG), true).performTextReplacement("")
        click(MED_FORM_SAVE_TAG)
        until { meds().size == 1 }
        assertThat(meds().single().doseMg).isNull() // optional
        assertThat(meds().single().ingredient).isEqualTo(Ingredient.SEMAGLUTIDE)
    }

    @Test
    fun `FR-MA103 limits show from 80 percent and stop at the limit, typed one character at a time`() {
        setUp()
        val before = MedicationRepository.guardHits
        show()
        type(MED_FORM_NAME_TAG, "n".repeat(47))
        assertThat(shown("${MED_FORM_NAME_TAG}_counter")).isFalse()
        type(MED_FORM_NAME_TAG, "n")
        until { shown("${MED_FORM_NAME_TAG}_counter") }
        assertThat(textShown("48/60")).isTrue()
        assertThat(textShown("That's the maximum")).isFalse()
        type(MED_FORM_NAME_TAG, "n".repeat(15)) // 63 typed: three are not taken
        assertThat(value(MED_FORM_NAME_TAG)).hasLength(MedicationRepository.NAME_MAX)
        until { textShown("60/60") && textShown("That's the maximum") }
        click(MED_FORM_NEXT_TAG)
        click(MED_FORM_NEXT_TAG)
        type(MED_FORM_DOSE_TAG, "d".repeat(MedicationRepository.DOSE_MAX + 2))
        assertThat(value(MED_FORM_DOSE_TAG)).hasLength(MedicationRepository.DOSE_MAX)
        // Instructions: 1,000 (was 120). The bulk in one input, the last characters one at a time.
        scrollTo(MED_FORM_INSTRUCTIONS_TAG)
        compose.onNode(hasTestTag(MED_FORM_INSTRUCTIONS_TAG), true).performTextInput("i".repeat(995))
        type(MED_FORM_INSTRUCTIONS_TAG, "i".repeat(7))
        assertThat(value(MED_FORM_INSTRUCTIONS_TAG)).hasLength(MedicationRepository.INSTRUCTIONS_MAX)
        until { textShown("1000/1000") }
        click(MED_FORM_SAVE_TAG)
        until { meds().size == 1 }
        val m = meds().single()
        assertThat(m.name).hasLength(MedicationRepository.NAME_MAX)
        assertThat(m.instructions).hasLength(MedicationRepository.INSTRUCTIONS_MAX)
        // The repository's cut is a last guard only: the form never reaches it.
        assertThat(MedicationRepository.guardHits).isEqualTo(before)
    }

    @Test
    fun `FR-MA100 the edit is one page, prefilled, and keeps the same medication`() {
        val id = medication()
        show(id)
        until { shown(MED_FORM_NAME_TAG) }
        assertThat(shown(MED_FORM_STEP_TAG)).isFalse()
        assertThat(value(MED_FORM_NAME_TAG)).isEqualTo("Example injection")
        scrollTo(MED_FORM_TIME_TAG)
        assertThat(textShown("18:00")).isTrue()
        scrollTo(MED_FORM_DOSE_TAG)
        assertThat(value(MED_FORM_DOSE_TAG)).isEqualTo("2.5 mg")
        onScreen(MED_FORM_REMINDER_TAG)
        compose.onNode(hasTestTag(MED_FORM_REMINDER_TAG) and isToggleable(), true).performClick()
        click(MED_FORM_SAVE_TAG)
        until { !meds().single().reminderOn }
        assertThat(meds().single().id).isEqualTo(id)
        assertThat(rig.formVm.firstDose.value).isNull() // the first-dose question is for a new one only
    }

    @Test
    fun `F94_M1 FR-MA105 the first mg asks about the earlier marks with the same text - yes sets them, Undo clears`() {
        val id = medication()
        taken(id, LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 22))
        show(id)
        click(ingredientTag(Ingredient.TIRZEPATIDE.name))
        type(MED_FORM_MG_TAG, "2.5")
        click(MED_FORM_SAVE_TAG)
        until { meds().single().doseMg == 2.5 }
        until { textShown("to the 2 earlier injections recorded as") }
        val before = rig.bar.state.value?.group?.groupId
        click(MED_BACKFILL_YES_TAG)
        until { runBlocking { rig.med.pastWithoutMg(id, "2.5 mg") }.isEmpty() }
        assertThat(runBlocking { rig.t.db.medDoseDao().live() }.filter { it.doseMg == 2.5 }).hasSize(2)
        // The bar shows the backfill's own group before Undo (never the save's, which came first).
        until { rig.bar.state.value?.group?.groupId.let { it != null && it != before } }
        compose.waitForIdle()
        compose.onNode(hasText("Undo"), true).performClick()
        until { runBlocking { rig.med.pastWithoutMg(id, "2.5 mg") }.size == 2 }
    }

    @Test
    fun `FR-MA105 No leaves the earlier marks, and a later mg change does not ask again`() {
        val id = medication()
        taken(id, LocalDate.of(2026, 10, 15))
        show(id)
        click(ingredientTag(Ingredient.TIRZEPATIDE.name))
        type(MED_FORM_MG_TAG, "2.5")
        click(MED_FORM_SAVE_TAG)
        until { shown(MED_BACKFILL_NO_TAG) }
        assertThat(textShown("to the earlier injection recorded as")).isTrue()
        click(MED_BACKFILL_NO_TAG)
        until { rig.formVm.backfill.value == null }
        assertThat(runBlocking { rig.med.pastWithoutMg(id, "2.5 mg") }).hasSize(1)
        // A second mg is a dose change (FR-MA106), not a first: no question. The form opened again.
        opened.intValue++
        until { shown(MED_FORM_MG_TAG) && value(MED_FORM_MG_TAG) == "2.5" }
        compose.onNode(hasTestTag(MED_FORM_MG_TAG), true).performTextReplacement("5")
        click(MED_FORM_SAVE_TAG)
        until { meds().single().doseMg == 5.0 }
        compose.waitForIdle()
        assertThat(rig.formVm.backfill.value).isNull()
    }

    @Test
    fun `A-5 a weekday change after this week's mark says when the new day starts`() {
        val id = medication() // Thursday 18:00
        taken(id, LocalDate.of(2026, 11, 5)) // this week's dose, marked
        show(id)
        click("med_form_day_5") // Friday: 13.11 is after the marked week anyway — no line
        compose.waitForIdle()
        assertThat(shown(MED_FORM_PLAN_LINE_TAG)).isFalse()
        click("med_form_day_7") // Sunday: 8.11 is held back by the marked dose → 15.11
        until { shown(MED_FORM_PLAN_LINE_TAG) }
        assertThat(textShown("This week's dose is already marked. The new day starts from Sunday")).isTrue()
        assertThat(textShown("15.11")).isTrue()
        click("med_form_day_4") // back to the plan he has: no line
        until { !shown(MED_FORM_PLAN_LINE_TAG) }
    }

    @Test
    fun `FR-MA63 the dose count in the form - folded, a new pen starts full`() {
        setUp()
        show()
        type(MED_FORM_NAME_TAG, "Example injection")
        click(MED_FORM_NEXT_TAG)
        click(MED_FORM_NEXT_TAG)
        type(MED_FORM_DOSE_TAG, "2.5 mg")
        assertThat(shown(MED_FORM_SUPPLY_PER_TAG)).isFalse()
        click(MED_FORM_SUPPLY_TAG)
        type(MED_FORM_SUPPLY_PER_TAG, "4x") // x is not taken
        assertThat(value(MED_FORM_SUPPLY_PER_TAG)).isEqualTo("4")
        click(MED_FORM_SAVE_TAG)
        until { meds().size == 1 }
        assertThat(meds().single().supplyPerPack).isEqualTo(4)
        assertThat(meds().single().supplyCount).isEqualTo(4)
    }

    // ---- 016 T734d: the 1.8 screen's form cases (F47MedicationScreenTest), now on the 016 form ----------------------

    @Test
    fun `F47_M3 editing the dose text - a timeline entry from today with Undo, earlier doses keep their text`() {
        val id = medication()
        taken(id, LocalDate.of(2026, 10, 15))
        runBlocking {
            // The first text began earlier: move its timeline entry back so today's change is a new one.
            val m = rig.med.medications().single()
            rig.t.db.medicationDao().upsert(
                m.copy(
                    doseChangesJson = app.kalil.core.med.DoseChanges.encode(
                        app.kalil.core.med.DoseChanges.decode(m.doseChangesJson).map {
                            it.copy(fromDay = it.fromDay.minusDays(14))
                        },
                    ),
                ),
            )
        }
        show(id)
        until { shown(MED_FORM_DOSE_TAG) }
        onScreen(MED_FORM_DOSE_TAG).performTextReplacement("")
        type(MED_FORM_DOSE_TAG, "5 mg")
        val before = rig.bar.state.value?.group?.groupId
        click(MED_FORM_SAVE_TAG)
        until { meds().single().doseText == "5 mg" }
        runBlocking {
            val m = rig.med.medications().single()
            assertThat(app.kalil.core.med.DoseChanges.decode(m.doseChangesJson).map { it.text })
                .containsExactly("2.5 mg", "5 mg").inOrder()
            assertThat(rig.med.doses().single().doseText).isEqualTo("2.5 mg")
        }
        until { rig.bar.state.value?.group?.groupId.let { it != null && it != before } }
        compose.waitForIdle()
        compose.onNode(hasText("Undo"), true).performClick()
        until { meds().single().doseText == "2.5 mg" }
        assertThat(meds().single().id).isEqualTo(id)
    }

    @Test
    fun `F47_E3 five medications - a sixth is refused with the reason, nothing written`() {
        setUp()
        runBlocking {
            (1..5).forEach {
                rig.med.saveMedication(
                    MedDraft("Example $it", MedForm.PILL, MedSchedule.DAILY, null, 9 * 60, "1 tablet"),
                )
            }
        }
        show()
        type(MED_FORM_NAME_TAG, "Example 6")
        click(MED_FORM_NEXT_TAG)
        until { textShown("Step 2 of 3") }
        click(MED_FORM_NEXT_TAG)
        until { textShown("Step 3 of 3") }
        type(MED_FORM_DOSE_TAG, "1 tablet")
        click(MED_FORM_SAVE_TAG)
        until { textShown("Up to 5 medications") }
        assertThat(meds()).hasSize(5)
        assertThat(meds().none { it.name == "Example 6" }).isTrue()
    }

    @Test
    fun `F47_M1 a time inside quiet hours says it rings anyway (NC-7 a) - outside, nothing`() {
        val late = medication("Example late")
        runBlocking {
            val m = rig.med.medications().single { it.id == late }
            rig.t.db.medicationDao().upsert(m.copy(timeMin = 23 * 60))
        }
        val early = medication("Example early")
        val id = androidx.compose.runtime.mutableStateOf(late)
        compose.setContent { androidx.compose.runtime.key(id.value) { rig.MedForm(id.value) } }
        until { rig.formVm.ui.value.loaded }
        scrollTo(MED_FORM_TIME_TAG)
        until { textShown("inside quiet hours") }
        id.value = early
        compose.waitForIdle()
        scrollTo(MED_FORM_TIME_TAG)
        until { textShown("18:00") }
        assertThat(textShown("inside quiet hours")).isFalse()
    }
}
