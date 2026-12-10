package app.kalil.med

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.ScheduleChange
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 010 T586 (FR-L44, A-12): moving a weekly medication from Thursday 18:00 to Monday 09:00 keeps the old plan for the
 * past — the timeline gets the old plan from the start day and the new one from today; the dose texts and every
 * re-encode (a dose text change, A-11's start-day move) keep the schedule rows. TestDb: Saturday 2026-11-07, Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class T586ScheduleChangeRepoTest {
    private val t = TestDb()
    private val repo = MedicationRepository(t.db, t.dayClock)
    private val today = LocalDate.of(2026, 11, 7)
    private val start = LocalDate.of(2026, 10, 25)

    @After fun close() = t.db.close()

    private fun draft(weekday: Int, minute: Int, dose: String = "as prescribed") =
        MedDraft("Example", MedForm.INJECTION, MedSchedule.WEEKLY, weekday, minute, dose, startDay = start.toString())

    // 016 A-5 / A-23 (on purpose; was "the new from today"): Thursday 5.11 taken, changed on Saturday 7.11 to Monday —
    // Monday 9.11 would be 4 days after the dose, so nothing is due from today and the new plan starts Monday 16.11.
    @Test
    fun `F55_M1 FR-L44 weekday then dose text change - the old plan from its start, the new a week after the dose`() =
        runTest {
            val id = (repo.saveMedication(draft(4, 18 * 60)) as MedSave.Saved).id
            repo.answer(id, LocalDate.of(2026, 11, 5), null, DoseStatus.TAKEN)
            repo.saveMedication(draft(1, 9 * 60), id)
            val json = repo.medications().single().doseChangesJson
            assertThat(DoseChanges.decodeSchedules(json)).containsExactly(
                ScheduleChange(start, MedSchedule.WEEKLY, 4, 18 * 60),
                ScheduleChange(today, MedSchedule.NONE, null, null),
                ScheduleChange(LocalDate.of(2026, 11, 16), MedSchedule.WEEKLY, 1, 9 * 60),
            ).inOrder()
            assertThat(DoseChanges.decode(json).map { it.text }).containsExactly("as prescribed")
            // A dose-text change keeps the schedule rows.
            repo.saveMedication(draft(1, 9 * 60, "more, as prescribed"), id)
            val after = repo.medications().single().doseChangesJson
            assertThat(DoseChanges.decodeSchedules(after)).hasSize(3)
            assertThat(
                DoseChanges.decode(after).map {
                    it.text
                },
            ).containsExactly("as prescribed", "more, as prescribed")
        }

    @Test
    fun `FR-L44 only the dose text changed - no schedule row`() = runTest {
        val id = (repo.saveMedication(draft(4, 18 * 60)) as MedSave.Saved).id
        repo.saveMedication(draft(4, 18 * 60, "more, as prescribed"), id)
        assertThat(DoseChanges.decodeSchedules(repo.medications().single().doseChangesJson)).isEmpty()
    }

    @Test
    fun `F55_E1 changed on the due day after taking it - today stays under the old plan, the new from tomorrow`() =
        runTest {
            val id = (repo.saveMedication(draft(6, 9 * 60)) as MedSave.Saved).id // Saturday 09:00, today is Saturday
            repo.answer(id, today, null, DoseStatus.TAKEN)
            repo.saveMedication(draft(1, 9 * 60), id)
            // 016 A-5 / A-23 (on purpose; was Monday from tomorrow): today keeps the old plan (the taken dose counts),
            // nothing is due from tomorrow, and Monday starts at least 6 days after the dose — 16.11.
            assertThat(DoseChanges.decodeSchedules(repo.medications().single().doseChangesJson)).containsExactly(
                ScheduleChange(start, MedSchedule.WEEKLY, 6, 9 * 60),
                ScheduleChange(today.plusDays(1), MedSchedule.NONE, null, null),
                ScheduleChange(LocalDate.of(2026, 11, 16), MedSchedule.WEEKLY, 1, 9 * 60),
            ).inOrder()
        }
}
