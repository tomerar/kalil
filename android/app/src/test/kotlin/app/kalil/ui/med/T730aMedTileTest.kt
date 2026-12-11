package app.kalil.ui.med

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.backup.BackupLine
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTileKind
import app.kalil.core.med.MedTileLine
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
import app.kalil.med.MedicationRepository
import app.kalil.med.testModuleState
import app.kalil.qa.FlowTest
import app.kalil.ui.med.area.MedTileUi
import app.kalil.ui.med.area.MedTileViewModel
import app.kalil.ui.more.MoreItem
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import app.kalil.ui.theme.KalilTheme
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 016 T730a (FR-MA02, FR-MA23, FR-MA34, A-21, A-31; SC-MA1): More's medication tile — the hero's short line, the ring
 * only for a weekly hero, re-read at the hero's next boundary, and never a name or a dose. TestDb: Sat 2026-11-07
 * 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class T730aMedTileTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }
    private val scheduler = TestCoroutineScheduler()
    private var scope: CoroutineScope? = null
    private val vms = mutableListOf<androidx.lifecycle.ViewModel>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))

    @After fun reset() {
        scope?.cancel()
        // As T730bMedAreaWritesTest: stop the view models' WhileSubscribed upstream before resetMain().
        runBlocking { vms.forEach { it.viewModelScope.coroutineContext[Job]?.cancelAndJoin() } }
        Dispatchers.resetMain()
    }

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    private suspend fun weekly(weekday: Int = 6, time: Int = 18 * 60) = (
        repo.saveMedication(
            MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, weekday, time, "2.5 mg"),
        ) as MedSave.Saved
    ).id

    /** A collected tile model (WhileSubscribed needs a subscriber). */
    private fun tile(): MedTileViewModel {
        val vm = MedTileViewModel(repo, t.dayClock)
        vms += vm
        scope = CoroutineScope(Dispatchers.Main).also { s -> s.launch { vm.ui.collect {} } }
        return vm
    }

    private fun MedTileViewModel.waitFor(check: (MedTileUi?) -> Boolean): MedTileUi? = runBlocking(Dispatchers.IO) {
        withTimeout(TIMEOUT) {
            while (!check(ui.value)) delay(POLL)
        }
        ui.value
    }

    @Test
    fun `F96_R1 FR-MA02 module off - no tile state`() {
        val vm = tile()
        scheduler.advanceUntilIdle()
        runBlocking(Dispatchers.IO) { delay(SETTLE) }
        assertThat(vm.ui.value).isNull()
    }

    @Test
    fun `F91 FR-MA02 a weekly DUE reads today and its time with the full ring, then LATE at its boundary (A-31)`() {
        runBlocking {
            testModuleState(ctx, t).setEnabled(true)
            weekly()
        }
        val vm = tile()
        val due = vm.waitFor { it?.line != null }!!
        assertThat(due.line).isEqualTo(MedTileLine(MedTileKind.TODAY, at(7, 18)))
        assertThat(due.ring).isEqualTo(7)
        // 22:00 = unmarkedAfter: the tile re-reads at the boundary without any data change.
        t.advance(at(7, 22) - t.clock.millis())
        scheduler.advanceTimeBy(at(7, 22) - at(7, 13) + 1)
        assertThat(vm.waitFor { it?.line?.kind == MedTileKind.LATE }!!.ring).isEqualTo(7)
    }

    @Test
    fun `F91 FR-MA02 a mark reads taken with day one of the ring, and the tile never names the medication`() {
        val id = runBlocking {
            testModuleState(ctx, t).setEnabled(true)
            weekly().also { id ->
                val dueAt = at(7, 18)
                t.advance(at(7, 18, 5) - t.clock.millis())
                repo.answerDue(id, DueDose(id, LocalDate.of(2026, 11, 7), dueAt), DoseStatus.TAKEN, t.clock.millis())
            }
        }
        assertThat(id).isNotEmpty()
        val vm = tile()
        val taken = vm.waitFor { it?.line?.kind == MedTileKind.TAKEN }!!
        assertThat(taken.ring).isEqualTo(1)
        compose.setContent {
            KalilTheme { MoreScreen(MoreUi(med = true), BackupLine.Never, medTile = taken, zone = bangkok) {} }
        }
        compose.onNodeWithTag("more_med").assertContentDescriptionEquals("Medication, Taken ✓")
        compose.onNode(hasText("Example injection", substring = true)).assertDoesNotExist()
        compose.onNode(hasText("2.5 mg", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `FR-MA02 assumed 5 - a daily hero has no ring`() {
        runBlocking {
            testModuleState(ctx, t).setEnabled(true)
            repo.saveMedication(MedDraft("Example pill", MedForm.PILL, MedSchedule.DAILY, null, 18 * 60, "1 tablet"))
        }
        val vm = tile()
        val daily = vm.waitFor { it?.line != null }!!
        assertThat(daily.line!!.kind).isEqualTo(MedTileKind.TODAY)
        assertThat(daily.ring).isNull()
    }

    @Test
    fun `FR-MA02 the tile - title, line and ring in one TalkBack sentence, one tap opens the area`() {
        var opened: MoreItem? = null
        val ui = MedTileUi(MedTileLine(MedTileKind.ON_DAY, at(12, 10)), ring = 5)
        compose.setContent {
            KalilTheme {
                MoreScreen(MoreUi(med = true), BackupLine.Never, medTile = ui, zone = bangkok) { opened = it }
            }
        }
        compose.onNodeWithTag("more_med").assertContentDescriptionEquals(
            "Medication, Thursday · ⁨18:00⁩".let {
                // 12.11.2026 is a Thursday; the day comes from the locale, the time is isolated.
                "Medication, Thursday · ⁨10:00⁩"
            },
        )
        compose.onNode(hasTestTag("med_tile_ring"), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("more_med").performClick()
        assertThat(opened).isEqualTo(MoreItem.MED)
    }

    @Test
    fun `F97_E2 the More tile shows no name or dose in any state`() {
        // The tile's state has nowhere to hold a name or a dose: no text field at all (D-79).
        listOf(MedTileUi::class.java, MedTileLine::class.java).forEach { type ->
            assertThat(type.declaredFields.filter { it.type == String::class.java }).isEmpty()
        }
        var shown by androidx.compose.runtime.mutableStateOf<MedTileUi?>(null)
        compose.setContent {
            KalilTheme { MoreScreen(MoreUi(med = true), BackupLine.Never, medTile = shown, zone = bangkok) {} }
        }
        val states = MedTileKind.entries.map { MedTileUi(MedTileLine(it, at(12, 10)), ring = 3) } + MedTileUi(null)
        states.forEach { ui ->
            shown = ui
            compose.waitForIdle()
            val node = compose.onNodeWithTag("more_med").fetchSemanticsNode()
            val read = node.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) {
                emptyList()
            }.joinToString() + node.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) {
                emptyList()
            }.joinToString()
            listOf("Example", "mg", "tablet", "injection").forEach { assertThat(read).doesNotContain(it) }
        }
    }

    @Test
    fun `FR-MA02 no line and no ring yet - the tile still opens the area`() {
        var opened: MoreItem? = null
        compose.setContent {
            KalilTheme {
                MoreScreen(MoreUi(med = true), BackupLine.Never, medTile = null, zone = bangkok) { opened = it }
            }
        }
        compose.onNodeWithTag("more_med").assertContentDescriptionEquals("Medication")
        compose.onNode(hasTestTag("med_tile_ring"), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("more_med").performClick()
        assertThat(opened).isEqualTo(MoreItem.MED)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 20L
        const val SETTLE = 300L
    }
}
