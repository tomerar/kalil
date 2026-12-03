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

    @Test
    fun `FR-L44 a weekday change writes the old plan from the start day and the new one from today`() = runTest {
        val id = (repo.saveMedication(draft(4, 18 * 60)) as MedSave.Saved).id
        repo.answer(id, LocalDate.of(2026, 11, 5), null, DoseStatus.TAKEN)
        repo.saveMedication(draft(1, 9 * 60), id)
        val json = repo.medications().single().doseChangesJson
        assertThat(DoseChanges.decodeSchedules(json)).containsExactly(
            ScheduleChange(start, MedSchedule.WEEKLY, 4, 18 * 60),
            ScheduleChange(today, MedSchedule.WEEKLY, 1, 9 * 60),
        ).inOrder()
        assertThat(DoseChanges.decode(json).map { it.text }).containsExactly("as prescribed")
        // A dose-text change keeps the schedule rows.
        repo.saveMedication(draft(1, 9 * 60, "more, as prescribed"), id)
        val after = repo.medications().single().doseChangesJson
        assertThat(DoseChanges.decodeSchedules(after)).hasSize(2)
        assertThat(DoseChanges.decode(after).map { it.text }).containsExactly("as prescribed", "more, as prescribed")
    }

    @Test
    fun `FR-L44 only the dose text changed - no schedule row`() = runTest {
        val id = (repo.saveMedication(draft(4, 18 * 60)) as MedSave.Saved).id
        repo.saveMedication(draft(4, 18 * 60, "more, as prescribed"), id)
        assertThat(DoseChanges.decodeSchedules(repo.medications().single().doseChangesJson)).isEmpty()
    }
}
