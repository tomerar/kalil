package app.kalil.ui.med

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.reminders.QuietHours
import app.kalil.data.KalilDatabase
import app.kalil.med.DoseWrite
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.screenshot.MedSamples
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.SettingsSection
import app.kalil.ui.settings.SettingsScreen
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import javax.inject.Inject

/**
 * 009 T567 (FR-RX10, RX11, RX17, RX19, RX70; A-12; NC-4): the form and the medication screen through Settings.
 * Invented names only. Text is typed one character at a time (the 1.0.1 lesson).
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F47MedicationScreenTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var module: ModuleState

    @Inject lateinit var repo: MedicationRepository

    @Inject lateinit var clock: app.kalil.data.repo.DayClock

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            BackupSeed.seed(db)
            module.setEnabled(true)
            repo.markIntroSeen()
        }
    }

    private fun waitText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    private fun waitTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 10_000)

    private fun type(tag: String, text: String) = text.forEach {
        compose.onNodeWithTag(tag).performTextInput(it.toString())
    }

    private fun draft(name: String, dose: String = "as prescribed") =
        MedDraft(name, MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, dose)

    private fun open() = compose.setContent {
        KalilTheme { SettingsScreen(onBack = {}, section = SettingsSection.MEDICATION) }
    }

    @Test
    fun `D9-07 FR-RX13 a dose's taken-at time and note are edited from the history - Undo puts them back`() {
        val doseId = runBlocking {
            val med = (repo.saveMedication(draft("Example injection")) as MedSave.Saved).id
            val now = clock.nowMillis()
            (
                repo.answer(
                    med,
                    LocalDate.parse(clock.today()),
                    now,
                    DoseStatus.TAKEN,
                    takenAt = now,
                ) as DoseWrite.Written
            )
                .id
        }
        val before = runBlocking { repo.doses().single() }
        open()
        waitTag("med_dose_$doseId")
        compose.onNodeWithTag("med_dose_$doseId").performScrollTo().performClick() // tap 1
        waitTag("med_dose_edit")
        compose.onNodeWithTag("med_dose_edit_day_1").performClick() // the day before
        type("med_dose_edit_note", "after lunch")
        compose.onNodeWithTag("med_dose_edit_save").performClick()
        compose.waitUntil(10_000) { runBlocking { repo.doses().single().note } == "after lunch" }
        val row = runBlocking { repo.doses().single() }
        val zone = runBlocking { clock.zone() }
        val expected = java.time.Instant.ofEpochMilli(before.takenAt!!).atZone(zone).minusDays(1)
            .withSecond(0).withNano(0).toInstant().toEpochMilli()
        assertThat(row.takenAt).isEqualTo(expected)
        assertThat(row.id).isEqualTo(before.id) // still the answer to that due (A-2)
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        waitText("Dose updated")
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(10_000) { runBlocking { repo.doses().single().note } == null }
        assertThat(runBlocking { repo.doses().single().takenAt }).isEqualTo(before.takenAt)
    }

    @Test
    fun `F46_G1 the first medication - add, a name from the short list, the dose in his words, save`() {
        open()
        waitTag("med_empty")
        compose.onNodeWithText("Add medication").performClick() // tap 1
        waitTag("med_form")
        type("med_form_name", "Sema")
        compose.onNodeWithText("Semaglutide").performClick() // tap 2 (NC-4: a pick, free text always allowed)
        type("med_form_dose", "as the label says")
        compose.onNodeWithTag("med_form_save").performScrollTo().performClick() // tap 3
        waitTag("med_screen")
        runBlocking {
            val m = repo.medications().single()
            assertThat(m.name).isEqualTo("Semaglutide")
            assertThat(m.doseText).isEqualTo("as the label says")
            assertThat(m.form).isEqualTo(MedForm.INJECTION)
            assertThat(m.sitesOff).contains("ARM_R") // A-12: arms listed but off
        }
        compose.onNodeWithText("as the label says", substring = true).assertExists()
    }

    @Test
    fun `T567 the form refuses to save without a name or a dose - and says what is missing`() {
        open()
        waitTag("med_empty")
        compose.onNodeWithText("Add medication").performClick()
        waitTag("med_form")
        compose.onNodeWithTag("med_form_save").performScrollTo().performClick()
        compose.onNodeWithText("Fill in a name and the dose as prescribed.").assertExists()
        runBlocking { assertThat(repo.medications()).isEmpty() }
    }

    @Test
    fun `F47_M3 editing the dose text - a timeline entry from today with Undo, earlier doses keep their text`() {
        val id = runBlocking {
            val id = (repo.saveMedication(draft("Example injection", "2 units as prescribed")) as MedSave.Saved).id
            val due = LocalDate.parse(repo.medications().single().startDay)
            assertThat(repo.answer(id, due, null, DoseStatus.TAKEN)).isInstanceOf(DoseWrite.Written::class.java)
            // The first text began earlier: move its timeline entry back so today's change is a new one.
            val m = repo.medications().single()
            db.medicationDao().upsert(
                m.copy(
                    doseChangesJson = DoseChanges.encode(
                        DoseChanges.decode(m.doseChangesJson).map {
                            it.copy(fromDay = it.fromDay.minusDays(14))
                        },
                    ),
                ),
            )
            id
        }
        open()
        waitTag("med_screen")
        compose.onNodeWithContentDescription("Edit Example injection").performClick()
        waitTag("med_form")
        compose.onNodeWithTag("med_form_dose").performTextReplacement("")
        type("med_form_dose", "5 units as prescribed")
        compose.onNodeWithTag("med_form_save").performScrollTo().performClick()
        waitText("Dose updated from today")
        runBlocking {
            val m = repo.medications().single()
            assertThat(m.doseText).isEqualTo("5 units as prescribed")
            assertThat(DoseChanges.decode(m.doseChangesJson).map { it.text })
                .containsExactly("2 units as prescribed", "5 units as prescribed").inOrder()
            assertThat(repo.doses().single().doseText).isEqualTo("2 units as prescribed")
        }
        waitText("Dose changes")
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(10_000) { runBlocking { repo.medications().single().doseText == "2 units as prescribed" } }
        runBlocking { assertThat(repo.medications().single().id).isEqualTo(id) }
    }

    @Test
    fun `F48_G1 F48_M1 the screen - a chip and its severity in 2 taps, a stronger one the same day keeps one row`() {
        runBlocking { repo.saveMedication(draft("Example injection")) }
        open()
        waitTag("med_screen")
        compose.onNodeWithTag("se_chip_NAUSEA").performScrollTo().performClick() // tap 1
        compose.onNodeWithTag("se_sev_MILD").performScrollTo().performClick() // tap 2
        compose.waitUntil(10_000) { runBlocking { repo.sideEffectsSince("2026-01-01") }.size == 1 }
        waitText("Saved · Nausea · Mild")
        compose.onNodeWithTag("se_chip_NAUSEA").performScrollTo().performClick()
        compose.onNodeWithTag("se_sev_SEVERE").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            runBlocking { repo.sideEffectsSince("2026-01-01") }.singleOrNull()?.severity ==
                app.kalil.core.med.Severity.SEVERE
        }
        waitTag("se_dots_NAUSEA")
    }

    @Test
    fun `F48_G3 the care card from the module's menu and from the screen`() {
        runBlocking { repo.saveMedication(draft("Example injection")) }
        open()
        waitTag("med_screen")
        compose.onNodeWithTag("med_menu").performClick()
        waitTag("med_menu_help")
        compose.onNodeWithTag("med_menu_help").performClick()
        waitTag("care_card")
        compose.onNodeWithTag("care_ok").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("care_card")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("med_help").performScrollTo().performClick()
        waitTag("care_card")
        compose.onNodeWithTag("care_ok").performClick()
    }

    @Test
    fun `F47_E3 five medications - no sixth, ending one keeps its history and frees a place`() {
        runBlocking { (1..5).forEach { repo.saveMedication(draft("Example $it")) } }
        val first = runBlocking { repo.medications().first() }
        runBlocking { repo.answer(first.id, LocalDate.parse(first.startDay), null, DoseStatus.TAKEN) }
        open()
        waitTag("med_screen")
        compose.onNodeWithTag("med_add").assertDoesNotExist()
        compose.onNodeWithText("Up to 5 medications. Use „End treatment“ on one to add another.").performScrollTo()
        compose.onNodeWithContentDescription("End treatment with Example 1").performScrollTo().performClick()
        waitText("Treatment ended — history kept")
        runBlocking {
            assertThat(repo.medications().count { it.endedDay == null }).isEqualTo(4)
            assertThat(repo.medications()).hasSize(5) // kept, not deleted
            assertThat(repo.doses()).hasSize(1)
        }
        waitTag("med_add")
        waitText("· ended")
        compose.onNode(hasText("Example 1", substring = true) and hasText("· ended", substring = true)).assertExists()
        // Its dose stays in the history list.
        compose.onNode(hasText("Example 1", substring = true) and hasText("taken", substring = true)).assertExists()
    }
}

/** The form and the screen alone (no Hilt): the quiet-hours line and TalkBack names, with invented data. */
@RunWith(AndroidJUnit4::class)
class F47MedicationFormTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F47_M1 a time inside quiet hours says it rings anyway (NC-7 a) - outside, nothing`() {
        var minute by mutableIntStateOf(23 * 60)
        compose.setContent {
            KalilTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    key(minute) {
                        MedicationForm(
                            initial = MedSamples.injection.copy(timeMin = minute),
                            today = LocalDate.of(2026, 11, 7),
                            quiet = QuietHours(22 * 60 + 30, 7 * 60),
                            onSave = {},
                            onCancel = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("The time is inside quiet hours — the reminder will ring anyway.").assertExists()
        minute = 18 * 60
        compose.waitForIdle()
        compose.onNodeWithText("The time is inside quiet hours — the reminder will ring anyway.").assertDoesNotExist()
    }

    @Test
    fun `F47_U1 the screen - TalkBack names each button with its medication, the footer once`() {
        compose.setContent {
            KalilTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MedicationScreen(MedSamples.state, MedScreenActions(), MedSamples.zone)
                }
            }
        }
        compose.onNodeWithContentDescription("Edit Example injection").assertExists()
        compose.onNodeWithContentDescription("End treatment with Sample tablet").assertExists()
        compose.onNodeWithText("Questions about the medication — ask your doctor or pharmacist").assertExists()
        compose.onNodeWithText("Old sample", substring = true).assertExists()
        compose.onNodeWithText("· ended 20.10.2026", substring = true).assertExists()
    }
}
