package app.kalil.med

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * F1-17 (H1-9, P9 + FR-H41): the medication snackbar's „בטל“ puts back only what its own write left — a row he
 * changed since (a dose's time or note, the medication edited again) is kept and nothing is written.
 */
@RunWith(AndroidJUnit4::class)
class F117MedUndoPreconditionTest : FlowTest() {
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }

    @Before fun setUp() {
        kotlinx.coroutines.runBlocking { testModuleState(ctx, t).setEnabled(true) }
    }

    private fun draft(dose: String) = MedDraft("Example A", MedForm.PILL, MedSchedule.DAILY, null, 9 * 60, dose)

    @Test
    fun `F1-17 the answer's Undo after he edited the dose keeps his edit`() = runTest {
        val med = (repo.saveMedication(draft("1 pill")) as MedSave.Saved).id
        val answered = repo.answer(med, LocalDate.parse("2026-11-07"), null, DoseStatus.TAKEN) as DoseWrite.Written
        t.advance(60_000)
        repo.editDose(answered.id, null, "with breakfast")

        repo.undo(answered.undo) // the snackbar's „בטל“, still on screen
        val dose = t.db.medDoseDao().get(answered.id)!!
        assertThat(dose.deletedAt).isNull()
        assertThat(dose.note).isEqualTo("with breakfast")
    }

    @Test
    fun `F1-17 a medication edit's Undo after a second edit keeps the second`() = runTest {
        val med = (repo.saveMedication(draft("1 pill")) as MedSave.Saved).id
        val first = repo.saveMedication(draft("2 pills"), med) as MedSave.Saved
        t.advance(60_000)
        repo.saveMedication(draft("3 pills"), med)

        repo.undo(first.undo)
        assertThat(t.db.medicationDao().get(med)!!.doseText).isEqualTo("3 pills")
    }

    @Test
    fun `F1-17 an Undo with nothing changed since still puts the rows back`() = runTest {
        val med = (repo.saveMedication(draft("1 pill")) as MedSave.Saved).id
        val answered = repo.answer(med, LocalDate.parse("2026-11-07"), null, DoseStatus.TAKEN) as DoseWrite.Written
        assertThat(repo.undo(answered.undo)).isTrue()
        assertThat(t.db.medDoseDao().get(answered.id)!!.deletedAt).isNotNull()
    }
}
