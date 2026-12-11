package app.kalil.ui.med.area

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.JournalTables
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.HeroKind
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.RevertResult
import app.kalil.med.DoseWrite
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
import app.kalil.med.MedicationRepository
import app.kalil.med.testModuleState
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 016 T736 (QA F91 B1, I1, R1; F94 I1, R1): a second answer for one due writes nothing; a mark that reached the
 * database before the process died is the hero's TAKEN on reopen, once; „לא לקחתי“ holds until undone from
 * „שינויים“, which brings the open dose back; a mark while the chart is open changes its data once, and its undo
 * brings the curve and the count back. TestDb: Sat 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class MedAreaCasesTest : FlowTest() {
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val writer by lazy { ChangeWriter.forDatabase(t.db, t.dayClock) }
    private val repo by lazy { MedicationRepository(t.db, t.dayClock, changes = writer) }
    private val scheduler = TestCoroutineScheduler()
    private val scopes = mutableListOf<CoroutineScope>()
    private val vms = mutableListOf<MedAreaViewModel>()

    @Before fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
        runBlocking { testModuleState(ctx, t).setEnabled(true) }
    }

    @After fun reset() {
        scopes.forEach { it.cancel() }
        runBlocking { vms.forEach { it.viewModelScope.coroutineContext[Job]?.cancelAndJoin() } }
        Dispatchers.resetMain()
    }

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    /** A fresh view model, as after a process start. */
    private fun area(): MedAreaViewModel {
        val vm = MedAreaViewModel(
            repo,
            t.dayClock,
            app.kalil.data.repo.WeightRepository(t.db.weightEntryDao(), t.dayClock),
            app.kalil.med.MedDeviceEffects(
                app.kalil.data.local.DeviceLocalStore(java.nio.file.Files.createTempDirectory("med").toFile()),
                ctx,
            ),
        )
        vms += vm
        scopes += CoroutineScope(Dispatchers.Main).also { s -> s.launch { vm.ui.collect {} } }
        return vm
    }

    private fun <T> eventually(read: suspend () -> T, check: (T) -> Boolean): T = runBlocking(Dispatchers.IO) {
        var value = read()
        withTimeout(TIMEOUT) {
            while (!check(value)) {
                delay(POLL)
                value = read()
            }
        }
        value
    }

    /** Saturday 18:00 weekly. */
    private val weekly = MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 6, 18 * 60, "2.5 mg")

    private fun saturday(id: String) = LocalDate.of(2026, 11, 7).let { DueDose(id, it, at(7, 18)) }

    private suspend fun groups() = t.db.changeJournalDao().all().map { it.groupId }.toSet()

    @Test
    fun `F91_B1 an answer for an answered due is refused with the row it found and writes nothing`() = runBlocking {
        val id = (repo.saveMedication(weekly) as MedSave.Saved).id
        t.advance(at(7, 18, 5) - t.clock.millis())
        assertThat(repo.answerDue(id, saturday(id), DoseStatus.TAKEN)).isInstanceOf(DoseWrite.Written::class.java)
        val rows = repo.doses()
        val journal = groups()
        t.advance(60_000)
        val again = repo.answerDue(id, saturday(id), DoseStatus.SKIPPED)
        assertThat(again).isInstanceOf(DoseWrite.AlreadyMarked::class.java)
        assertThat((again as DoseWrite.AlreadyMarked).row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(repo.doses()).isEqualTo(rows)
        assertThat(groups()).isEqualTo(journal)
        // A time in the future is never written: it becomes now.
        assertThat(rows.single().takenAt).isAtMost(t.clock.millis())
    }

    @Test
    fun `F91_I1 the process dies after the write - the reopened area shows TAKEN once, its pill is the feel pill`() {
        val id = runBlocking { (repo.saveMedication(weekly) as MedSave.Saved).id }
        t.advance(at(7, 18, 5) - t.clock.millis())
        // The write lands; the UI that would have played the check never runs (the process is gone).
        runBlocking { repo.answerDue(id, saturday(id), DoseStatus.TAKEN, site = null) }
        val reopened = area()
        val ui = eventually({ reopened.ui.value }) { it.loaded && it.hero?.state?.kind == HeroKind.TAKEN }
        assertThat(ui.pill()).isEqualTo(MedPill.FEEL)
        val rows = runBlocking { repo.doses() }
        assertThat(rows.filter { it.medicationId == id }).hasSize(1)
        val marks = runBlocking { t.db.changeJournalDao().all() }.filter { it.tableName == JournalTables.MED_DOSE }
        assertThat(marks.map { it.groupId }.toSet()).hasSize(1)
    }

    @Test
    fun `F91_R1 I didn't take it holds until the next evening - undone from Changes, the dose is open again`() {
        val id = runBlocking { (repo.saveMedication(weekly) as MedSave.Saved).id }
        t.advance(at(7, 22, 30) - t.clock.millis())
        val vm = area()
        eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.LATE }
        vm.skipHero()
        val row = eventually({ repo.doses().firstOrNull { it.medicationId == id } }) { it != null }!!
        assertThat(row.status).isEqualTo(DoseStatus.SKIPPED)
        eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.SKIPPED }
        // Still SKIPPED the next morning (the state holds until the evening before the next dose).
        t.advance(at(8, 9) - t.clock.millis())
        val morning = area()
        assertThat(eventually({ morning.ui.value }) { it.loaded }.hero!!.state.kind).isEqualTo(HeroKind.SKIPPED)
        // „שינויים“ reverts the group: the dose is open again (LATE), no row left.
        val group = runBlocking { t.db.changeJournalDao().latestGroupOf(JournalTables.MED_DOSE, row.id)!! }
        assertThat(runBlocking { writer.revert(group) }).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(runBlocking { repo.doses() }.filter { it.medicationId == id }).isEmpty()
        val after = area()
        assertThat(eventually({ after.ui.value }) { it.loaded }.hero!!.state.kind).isEqualTo(HeroKind.LATE)
    }

    private val withMg = weekly.copy(
        ingredient = app.kalil.core.med.Ingredient.TIRZEPATIDE,
        doseMg = 2.5,
        supplyPerPack = 4,
        supplyLeft = 4,
    )

    @Test
    fun `F94_I1 a mark while the chart is open - the chart data changes once`() {
        val id = runBlocking { (repo.saveMedication(withMg) as MedSave.Saved).id }
        t.advance(at(7, 18, 5) - t.clock.millis())
        val vm = area()
        eventually({ vm.ui.value }) { it.loaded && it.hero?.state?.kind == HeroKind.DUE }
        val seen = java.util.Collections.synchronizedList(mutableListOf<List<MedChartUi>>())
        scopes += CoroutineScope(Dispatchers.Main).also { s ->
            s.launch {
                vm.ui.map { it.charts }.distinctUntilChanged().collect { seen += it }
            }
        }
        eventually({ seen.size }) { it >= 1 }
        runBlocking { repo.answerDue(id, saturday(id), DoseStatus.TAKEN) }
        eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.TAKEN }
        runBlocking { delay(SETTLE) }
        assertThat(seen).hasSize(2)
        assertThat(seen.last().map { it.level }).isNotEqualTo(seen.first().map { it.level })
    }

    @Test
    fun `F94_R1 undo a mark - the curve and the supply are back to what they were`() {
        val id = runBlocking { (repo.saveMedication(withMg) as MedSave.Saved).id }
        t.advance(at(7, 18, 5) - t.clock.millis())
        val vm = area()
        val before = eventually({ vm.ui.value }) { it.loaded && it.hero?.state?.kind == HeroKind.DUE }
        val left = { runBlocking { repo.supplyLeft(t.db.medicationDao().get(id)!!) } }
        assertThat(left()).isEqualTo(4)
        t.advance(60_000)
        runBlocking { repo.answerDue(id, saturday(id), DoseStatus.TAKEN) }
        val marked = eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.TAKEN }
        assertThat(left()).isEqualTo(3)
        assertThat(marked.charts.map { it.level }).isNotEqualTo(before.charts.map { it.level })
        val row = runBlocking { repo.doses() }.single { it.medicationId == id }
        val group = runBlocking { t.db.changeJournalDao().latestGroupOf(JournalTables.MED_DOSE, row.id)!! }
        assertThat(runBlocking { writer.revert(group) }).isInstanceOf(RevertResult.Reverted::class.java)
        val after = eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.DUE }
        assertThat(after.charts.map { it.level to it.weight }).isEqualTo(before.charts.map { it.level to it.weight })
        assertThat(after.supply.map { it.left }).isEqualTo(before.supply.map { it.left })
        assertThat(left()).isEqualTo(4)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 20L
        const val SETTLE = 500L
    }
}
