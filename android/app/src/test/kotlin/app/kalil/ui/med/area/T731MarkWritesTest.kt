package app.kalil.ui.med.area

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.InjectionSite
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
 * 016 T731 (FR-MA40, FR-MA41, FR-MA42, FR-MA64, P14): the sheet's „סיום“ through the real repository — a late mark on
 * the due day keeps that real time and the chosen site; an early mark answers the next open due; „קניתי עט“ adds a pen
 * to what is left. Each one journaled change. TestDb: Sat 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class T731MarkWritesTest : FlowTest() {
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }
    private val scheduler = TestCoroutineScheduler()
    private var scope: CoroutineScope? = null
    private val vms = mutableListOf<androidx.lifecycle.ViewModel>()

    @Before fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
        runBlocking { testModuleState(ctx, t).setEnabled(true) }
    }

    @After fun reset() {
        scope?.cancel()
        // As T730bMedAreaWritesTest: stop the view models' WhileSubscribed upstream before resetMain().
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
    fun `F91 FR-MA41 a late mark on the due day keeps that time and the chosen site`() {
        val id = runBlocking { save(weekly) }
        t.advance(at(7, 22, 30) - t.clock.millis())
        val vm = area()
        val ui = eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.LATE }
        val sheet = ui.sheetFor()!!
        assertThat(sheet.late).isTrue()
        vm.markFromSheet(sheet, sheet.target.at, InjectionSite.THIGH_R)
        val row = eventually({ repo.doses().firstOrNull { it.medicationId == id } }) { it != null }!!
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(row.takenAt).isEqualTo(at(7, 18))
        assertThat(row.site).isEqualTo(InjectionSite.THIGH_R)
        assertThat(row.id).isEqualTo(DoseIds.scheduled(id, java.time.LocalDate.of(2026, 11, 7)))
    }

    @Test
    fun `FR-MA40 an early mark from BETWEEN answers the next open due - the schedule never moves`() {
        val id = runBlocking { save(weekly) }
        t.advance(at(7, 18, 5) - t.clock.millis())
        val vm = area()
        eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.DUE }
        vm.markHeroNow()
        eventually({ repo.doses().count { it.medicationId == id } }) { it == 1 }
        t.advance(at(10, 12) - t.clock.millis())
        vm.refresh()
        val ui = eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.BETWEEN }
        val sheet = ui.sheetFor()!!
        assertThat(sheet.late).isFalse()
        assertThat(sheet.target.date).isEqualTo(java.time.LocalDate.of(2026, 11, 14))
        assertThat(sheet.floor).isAtLeast(at(7, 18, 6)) // A-17: after last week's mark
        vm.markFromSheet(sheet, at(10, 12), null)
        val early = eventually({ repo.doses().firstOrNull { it.id == DoseIds.scheduled(id, sheet.target.date) } }) {
            it != null
        }!!
        assertThat(early.takenAt).isEqualTo(at(10, 12))
        assertThat(eventually({ vm.ui.value }) { it.hero?.state?.kind == HeroKind.EARLY }.hero!!.state.target)
            .isNotEqualTo(sheet.target) // the next one is the week after; Saturday 18:00 stays
    }

    @Test
    fun `FR-MA64 I bought a pen - added to what is left, journaled`() {
        val id = runBlocking { save(weekly.copy(supplyPerPack = 4, supplyLeft = 1)) }
        val vm = area()
        val journal = runBlocking { t.db.changeJournalDao().count() }
        vm.bought(id)
        val med = eventually({ t.db.medicationDao().get(id) }) { it?.supplyCount == 5 }!!
        assertThat(med.supplyCount).isEqualTo(5)
        assertThat(runBlocking { t.db.changeJournalDao().count() }).isGreaterThan(journal)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 20L
    }
}
