package app.kalil.ui.med.area

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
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
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 016 T730b (FR-MA31, FR-MA43, FR-MA44, P14): the page's one-tap writes — the DUE pill marks now with the suggested
 * site, „לא לקחתי“ in LATE writes SKIPPED, a daily row's circle marks that medication — each one journaled change.
 * TestDb: Sat 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class T730bMedAreaWritesTest : FlowTest() {
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }
    private val scheduler = TestCoroutineScheduler()
    private var scope: CoroutineScope? = null
    private val vms = mutableListOf<MedAreaViewModel>()

    @Before fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
        runBlocking { testModuleState(ctx, t).setEnabled(true) }
    }

    @After fun reset() {
        scope?.cancel()
        // The view model's `stateIn(WhileSubscribed)` keeps its upstream alive on viewModelScope after the collector
        // goes; a Room emission could then dispatch to Main while resetMain() runs (a flaky "used concurrently").
        runBlocking { vms.forEach { it.viewModelScope.coroutineContext[Job]?.cancelAndJoin() } }
        Dispatchers.resetMain()
    }

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    private suspend fun save(draft: MedDraft) = (repo.saveMedication(draft) as MedSave.Saved).id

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
        scope = CoroutineScope(Dispatchers.Main).also { s -> s.launch { vm.ui.collect {} } }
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

    private val weekly = MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 6, 18 * 60, "2.5 mg")

    @Test
    fun `F91 FR-MA43 the DUE pill marks now with the suggested site, journaled`() {
        val id = runBlocking { save(weekly) }
        t.advance(at(7, 18, 5) - t.clock.millis())
        val vm = area()
        val ui = eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.DUE }
        val suggested = ui.hero!!.suggested
        assertThat(suggested).isNotNull()
        val journal = runBlocking { t.db.changeJournalDao().count() }
        vm.markHeroNow()
        val row = eventually({ repo.doses().firstOrNull { it.medicationId == id } }) { it != null }!!
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(row.takenAt).isEqualTo(at(7, 18, 5))
        assertThat(row.site).isEqualTo(suggested)
        assertThat(runBlocking { t.db.changeJournalDao().count() }).isGreaterThan(journal)
        assertThat(eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.TAKEN }.hero!!.state.kind)
            .isEqualTo(HeroKind.TAKEN)
    }

    @Test
    fun `F91 FR-MA44 I didn't take it in LATE writes SKIPPED and never asks why`() {
        val id = runBlocking { save(weekly) }
        t.advance(at(7, 22, 30) - t.clock.millis())
        val vm = area()
        eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.LATE }
        vm.skipHero()
        val row = eventually({ repo.doses().firstOrNull { it.medicationId == id } }) { it != null }!!
        assertThat(row.status).isEqualTo(DoseStatus.SKIPPED)
        assertThat(row.takenAt).isNull()
        assertThat(row.site).isNull()
    }

    @Test
    fun `FR-MA31 a daily row's circle marks that pill now, the hero stays the weekly one`() {
        val pill = runBlocking {
            save(weekly)
            save(MedDraft("Example pill", MedForm.PILL, MedSchedule.DAILY, null, 18 * 60, "1 tablet"))
        }
        t.advance(at(7, 18, 5) - t.clock.millis())
        val vm = area()
        val ui = eventually({ vm.ui.value }) { it.rows.any { r -> r.med.id == pill && r.markable } }
        assertThat(ui.hero!!.med.id).isNotEqualTo(pill)
        vm.markRowNow(pill)
        val row = eventually({ repo.doses().firstOrNull { it.medicationId == pill } }) { it != null }!!
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(row.site).isNull() // FR-MA33: pills have no sites
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 20L
    }
}
