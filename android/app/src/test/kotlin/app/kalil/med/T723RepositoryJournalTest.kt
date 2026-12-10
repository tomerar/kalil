package app.kalil.med

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.RowKey
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.Ingredient
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.TestDb
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.RevertRefusal
import app.kalil.data.journal.RevertResult
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

/**
 * 016 T723 (FR-MA103, MA105, MA106, MA122, A-6, A-8, A-16, A-17, A-28, A-29, plan §2.3): the repository's new and
 * newly journaled writes. The area's undo is the journal revert (A-8): every test reverts the write's own group and
 * finds the exact rows from before. Invented names only. TestDb: Saturday 7.11.2026 13:00 in Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class T723RepositoryJournalTest {
    private val t = TestDb()
    private val writer = ChangeWriter.forDatabase(t.db, t.dayClock)
    private val repo = MedicationRepository(t.db, t.dayClock, changes = writer)
    private val zone = ZoneId.of("Asia/Bangkok")

    @After fun close() = t.close()

    @Suppress("LongParameterList")
    private fun draft(
        name: String = "Examplora",
        weekday: Int = 6,
        text: String = "2.5 mg",
        mg: Double? = null,
        ing: Ingredient? = null,
        instructions: String? = null,
        perPack: Int? = null,
        left: Int? = null,
    ) = MedDraft(
        name,
        MedForm.INJECTION,
        MedSchedule.WEEKLY,
        weekday,
        9 * 60,
        text,
        instructions = instructions,
        startDay = "2026-10-24",
        ingredient = ing,
        doseMg = mg,
        supplyPerPack = perPack,
        supplyLeft = left,
    )

    private suspend fun save(d: MedDraft = draft(), id: String? = null) = (
        repo.saveMedication(
            d,
            id,
        ) as MedSave.Saved
    ).id

    private fun due(id: String, date: LocalDate) =
        DueDose(id, date, date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli())

    private suspend fun med(id: String): MedicationEntity = t.db.medicationDao().get(id)!!

    private suspend fun dose(id: String): MedDoseEntity = t.db.medDoseDao().get(id)!!

    private suspend fun group(table: String, id: String) = t.db.changeJournalDao().latestGroupOf(table, id)!!

    private suspend fun revert(table: String, id: String) = writer.revert(group(table, id))

    private fun MedicationEntity.plain() = copy(updatedAt = 0)

    private fun MedDoseEntity.plain() = copy(updatedAt = 0)

    @Test
    fun `FR-MA122 save and end are journaled - each revert puts the exact row back`() = runTest {
        val id = save()
        val first = med(id)
        t.advance(60_000)
        save(draft(name = "Examplora Two", text = "5 mg"), id)
        assertThat(revert(JournalTables.MEDICATION, id)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(med(id).plain()).isEqualTo(first.plain())
        t.advance(60_000)
        repo.endMedication(id)
        assertThat(med(id).endedDay).isEqualTo("2026-11-07")
        assertThat(revert(JournalTables.MEDICATION, id)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(med(id).plain()).isEqualTo(first.plain())
    }

    @Test
    fun `A-6 a medication brought back takes the lowest free slot - with 5 active the revert is refused`() = runTest {
        val a = save(draft(name = "Alpha"))
        assertThat(med(a).notifSlot).isEqualTo(0)
        repo.endMedication(a)
        val endA = group(JournalTables.MEDICATION, a)
        val b = save(draft(name = "Beta"))
        assertThat(med(b).notifSlot).isEqualTo(0)
        assertThat(writer.revert(endA)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(med(a).endedDay).isNull()
        assertThat(med(a).notifSlot).isEqualTo(1) // Beta holds 0
        // End it again, fill up to 5 active, and the revert is refused with the rule, nothing written.
        repo.endMedication(a)
        val endAgain = group(JournalTables.MEDICATION, a)
        listOf("Gamma", "Delta", "Epsilon", "Zeta").forEach { save(draft(name = it)) }
        val ended = med(a)
        val result = writer.revert(endAgain)
        assertThat(result).isEqualTo(
            RevertResult.Changed(listOf(RowKey(JournalTables.MEDICATION, a)), RevertRefusal.TOO_MANY_ACTIVE),
        )
        assertThat(med(a)).isEqualTo(ended)
        assertThat(MedRevertGuardLimit.value).isEqualTo(MedicationRepository.MAX_ACTIVE)
    }

    @Test
    fun `A-6 a weekday change is not reverted once a dose was written after it - a text change still is`() = runTest {
        val id = save()
        t.advance(60_000)
        save(draft(weekday = 1), id)
        val change = group(JournalTables.MEDICATION, id)
        val before = med(id)
        t.advance(60_000)
        val w = repo.answerDue(id, due(id, LocalDate.of(2026, 10, 31)), DoseStatus.TAKEN) as DoseWrite.Written
        assertThat(writer.revert(change)).isEqualTo(RevertResult.Changed(listOf(RowKey(JournalTables.MED_DOSE, w.id))))
        assertThat(med(id)).isEqualTo(before)
        // A dose-text change has no plan in it: a later dose doesn't block its revert.
        t.advance(60_000)
        save(draft(weekday = 1, text = "5 mg"), id)
        t.advance(60_000)
        repo.answerDue(id, due(id, LocalDate.of(2026, 10, 24)), DoseStatus.TAKEN)
        assertThat(revert(JournalTables.MEDICATION, id)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(med(id).doseText).isEqualTo("2.5 mg")
    }

    @Test
    fun `A-16 A-17 answerDue snapshots the amount in effect on the due's date - a second answer is refused`() =
        runTest {
            val id = save(draft(mg = 2.5, ing = Ingredient.TIRZEPATIDE))
            t.advance(60_000)
            save(draft(text = "5 mg", mg = 5.0, ing = Ingredient.TIRZEPATIDE), id)
            // A late mark for last Saturday keeps last week's amount; today's due takes the new one.
            val late = repo.answerDue(id, due(id, LocalDate.of(2026, 10, 31)), DoseStatus.TAKEN) as DoseWrite.Written
            assertThat(dose(late.id).doseText).isEqualTo("2.5 mg")
            assertThat(dose(late.id).doseMg).isEqualTo(2.5)
            val now = t.clock.millis()
            val today = repo.answerDue(
                id,
                due(id, LocalDate.of(2026, 11, 7)),
                DoseStatus.TAKEN,
                takenAt = now + 3_600_000, // never in the future
                site = InjectionSite.THIGH_R,
            ) as DoseWrite.Written
            assertThat(dose(today.id).doseText).isEqualTo("5 mg")
            assertThat(dose(today.id).doseMg).isEqualTo(5.0)
            assertThat(dose(today.id).takenAt).isEqualTo(now)
            assertThat(dose(today.id).site).isEqualTo(InjectionSite.THIGH_R)
            val again = repo.answerDue(id, due(id, LocalDate.of(2026, 11, 7)), DoseStatus.SKIPPED)
            assertThat(again).isInstanceOf(DoseWrite.AlreadyMarked::class.java)
            // A skip has no amount; the revert of the mark leaves no live row.
            assertThat(revert(JournalTables.MED_DOSE, today.id)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(repo.doses().map { it.id }).containsExactly(late.id)
        }

    @Test
    fun `A-17 a time more than 6 days before the due is kept at the floor`() = runTest {
        val id = save()
        val d = due(id, LocalDate.of(2026, 11, 7))
        val w = repo.answerDue(id, d, DoseStatus.TAKEN, takenAt = d.at - 10 * 86_400_000L) as DoseWrite.Written
        assertThat(dose(w.id).takenAt).isEqualTo(d.at - 6 * 86_400_000L)
    }

    @Test
    fun `A-29 A-30 a first mg and ingredient with the text unchanged fill every entry with that text`() = runTest {
        val id = save()
        t.advance(60_000)
        save(draft(mg = 2.5, ing = Ingredient.SEMAGLUTIDE), id)
        val entries = DoseChanges.decode(med(id).doseChangesJson)
        assertThat(entries).hasSize(1)
        assertThat(entries.single().mg).isEqualTo(2.5)
        assertThat(entries.single().ingredient).isEqualTo(Ingredient.SEMAGLUTIDE)
        val w = repo.answerDue(id, due(id, LocalDate.of(2026, 10, 24)), DoseStatus.TAKEN) as DoseWrite.Written
        assertThat(dose(w.id).doseMg).isEqualTo(2.5)
        // A changed mg with the same text is a change: a new entry from today (FR-MA106).
        save(draft(mg = 5.0, ing = Ingredient.SEMAGLUTIDE), id)
        val after = DoseChanges.decode(med(id).doseChangesJson)
        assertThat(after.map { it.fromDay to it.mg }).containsExactly(
            LocalDate.of(2026, 10, 24) to 2.5,
            LocalDate.of(2026, 11, 7) to 5.0,
        ).inOrder()
    }

    @Test
    fun `FR-MA63 FR-MA64 bought a pen adds to what is left - the revert puts the count back`() = runTest {
        val id = save(draft(perPack = 4, left = 1))
        val counted = med(id)
        assertThat(counted.supplyCount).isEqualTo(1)
        assertThat(counted.supplySetAt).isEqualTo(t.clock.millis())
        t.advance(60_000)
        repo.answerDue(id, due(id, LocalDate.of(2026, 11, 7)), DoseStatus.TAKEN)
        t.advance(60_000)
        repo.logExtra(id, t.clock.millis(), null)
        assertThat(repo.supplyLeft(med(id))).isEqualTo(-1) // shown as 0
        val before = med(id)
        t.advance(60_000)
        repo.boughtPack(id)
        assertThat(med(id).supplyCount).isEqualTo(4) // max(−1, 0) + 4
        assertThat(med(id).supplySetAt).isEqualTo(t.clock.millis())
        assertThat(repo.supplyLeft(med(id))).isEqualTo(4)
        assertThat(revert(JournalTables.MEDICATION, id)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(med(id).plain()).isEqualTo(before.plain())
        // „יש לי עכשיו X“ starts a new count; not counting clears all three.
        t.advance(60_000)
        repo.setSupply(id, 4, 3)
        assertThat(med(id).supplyCount).isEqualTo(3)
        assertThat(repo.supplyLeft(med(id))).isEqualTo(3)
        repo.setSupply(id, null, null)
        assertThat(listOf(med(id).supplyPerPack, med(id).supplyCount, med(id).supplySetAt)).containsExactly(
            null,
            null,
            null,
        )
        // Not counting: the button writes nothing.
        val groups = t.db.changeJournalDao().all().map { it.groupId }.toSet()
        repo.boughtPack(id)
        assertThat(t.db.changeJournalDao().all().map { it.groupId }.toSet()).isEqualTo(groups)
    }

    @Test
    fun `FR-MA105 the backfill sets mg only on TAKEN marks with that text and no mg - one revert takes it back`() =
        runTest {
            val id = save()
            val a = repo.answerDue(id, due(id, LocalDate.of(2026, 10, 24)), DoseStatus.TAKEN) as DoseWrite.Written
            val b = repo.answerDue(id, due(id, LocalDate.of(2026, 10, 31)), DoseStatus.TAKEN) as DoseWrite.Written
            t.advance(60_000)
            save(draft(text = "5 mg"), id)
            val c = repo.answerDue(id, due(id, LocalDate.of(2026, 11, 7)), DoseStatus.TAKEN) as DoseWrite.Written
            assertThat(repo.pastWithoutMg(id, "2.5 mg").map { it.id }).containsExactly(a.id, b.id)
            t.advance(60_000)
            assertThat(repo.backfillMg(id, "2.5 mg", 2.5)).isEqualTo(2)
            assertThat(listOf(dose(a.id).doseMg, dose(b.id).doseMg, dose(c.id).doseMg)).containsExactly(2.5, 2.5, null)
            // One change for both rows.
            assertThat(group(JournalTables.MED_DOSE, a.id)).isEqualTo(group(JournalTables.MED_DOSE, b.id))
            assertThat(revert(JournalTables.MED_DOSE, a.id)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(listOf(dose(a.id).doseMg, dose(b.id).doseMg)).containsExactly(null, null)
            assertThat(repo.backfillMg(id, "2.5 mg", 1000.0)).isEqualTo(0) // FR-MA104: below 1,000 only
        }

    @Test
    fun `FR-MA80 hunger - one row per day, replaced, the same value writes nothing, the revert restores`() = runTest {
        repo.saveHunger("2026-11-07", 6)
        val first = t.db.medHungerDao().get("hunger-2026-11-07")!!
        t.advance(60_000)
        repo.saveHunger("2026-11-07", 3)
        val groups = t.db.changeJournalDao().all().map { it.groupId }.toSet()
        repo.saveHunger("2026-11-07", 3)
        assertThat(t.db.changeJournalDao().all().map { it.groupId }.toSet()).isEqualTo(groups)
        assertThat(repo.hungers().map { it.value }).containsExactly(3)
        assertThat(
            revert(JournalTables.MED_HUNGER, "hunger-2026-11-07"),
        ).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(
            t.db.medHungerDao().get("hunger-2026-11-07")!!.copy(updatedAt = 0),
        ).isEqualTo(first.copy(updatedAt = 0))
        repo.saveHunger("2026-11-06", 14)
        assertThat(t.db.medHungerDao().get("hunger-2026-11-06")!!.value).isEqualTo(10)
    }

    @Test
    fun `A-28 a TAKEN mark corrected to SKIPPED loses its time, site and mg - the revert puts them back`() = runTest {
        val id = save(draft(mg = 2.5, ing = Ingredient.TIRZEPATIDE))
        val w = repo.answerDue(
            id,
            due(id, LocalDate.of(2026, 11, 7)),
            DoseStatus.TAKEN,
            site = InjectionSite.ABDOMEN_L,
        ) as DoseWrite.Written
        val taken = dose(w.id)
        t.advance(60_000)
        repo.correctDose(w.id, DoseStatus.SKIPPED)
        assertThat(dose(w.id).status).isEqualTo(DoseStatus.SKIPPED)
        assertThat(listOf(dose(w.id).takenAt, dose(w.id).site, dose(w.id).doseMg)).containsExactly(null, null, null)
        assertThat(revert(JournalTables.MED_DOSE, w.id)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(dose(w.id).plain()).isEqualTo(taken.plain())
        // Back to TAKEN with a site: the amount of its due is snapshotted again.
        repo.correctDose(w.id, DoseStatus.SKIPPED)
        t.advance(60_000)
        repo.correctDose(w.id, DoseStatus.TAKEN, site = InjectionSite.ARM_R)
        assertThat(dose(w.id).doseMg).isEqualTo(2.5)
        assertThat(dose(w.id).site).isEqualTo(InjectionSite.ARM_R)
        assertThat(dose(w.id).takenAt).isEqualTo(due(id, LocalDate.of(2026, 11, 7)).at)
    }

    @Test
    fun `FR-MA103 instructions up to 1000 characters stay whole - the guard cuts only beyond and counts it`() =
        runTest {
            MedicationRepository.resetGuardForTest()
            val whole = "ש".repeat(1000)
            val id = save(draft(instructions = whole))
            assertThat(med(id).instructions).isEqualTo(whole)
            assertThat(MedicationRepository.guardHits).isEqualTo(0)
            save(draft(instructions = whole + "x"), id)
            assertThat(med(id).instructions).isEqualTo(whole)
            assertThat(MedicationRepository.guardHits).isEqualTo(1)
            MedicationRepository.resetGuardForTest()
        }
}

/** A-6: the guard's own copy of the limit (it lives in the data layer) — pinned to the repository's. */
private object MedRevertGuardLimit {
    val value = app.kalil.data.journal.MedRevertGuard.MAX_ACTIVE
}
