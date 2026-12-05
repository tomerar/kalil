package app.kalil.ui.today

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/** T444 (SM-F-12, G18): Today's chosen day is an absolute date; it resets by the app's clock and lifecycle. */
@RunWith(AndroidJUnit4::class)
class TodaySelectedDayTest {
    @get:Rule val tmp = TemporaryFolder()

    /** 2026-11-08 03:30 in Bangkok: still the logical day 2026-11-07 (the day starts at 04:00). */
    private val t = TestDb(Instant.parse("2026-11-07T20:30:00Z"))

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    private val made = mutableListOf<TodayViewModel>()

    @After fun close() {
        stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private suspend fun today() = LocalDate.parse(t.dayClock.today())

    @Test
    fun `F28_E5 SM-F-12 a past day shown at 03-30 is not shifted by the 04-00 rollover - Today shows today`() =
        runTest {
            val selected = SelectedDay(t.dayClock)
            assertThat(today()).isEqualTo(LocalDate.of(2026, 11, 7))
            selected.previous(today())
            assertThat(selected.shown(today())).isEqualTo(LocalDate.of(2026, 11, 6))
            t.advance(HOUR) // 04:30 — a new logical day
            assertThat(today()).isEqualTo(LocalDate.of(2026, 11, 8))
            // Not "1 day back" = 2026-11-07 (the old relative offset): the logical day changed → today.
            assertThat(selected.shown(today())).isNull()
            selected.previous(today()) // ‹ now counts from the new today
            assertThat(selected.shown(today())).isEqualTo(LocalDate.of(2026, 11, 7))
        }

    @Test
    fun `SM-F-12 G18 a short trip to the background keeps the chosen date, 30 minutes resets to today`() = runTest {
        val selected = SelectedDay(t.dayClock)
        t.advance(-HOUR * 3) // 00:30, well inside the logical day
        selected.previous(today())
        selected.previous(today())
        val chosen = selected.shown(today())
        assertThat(chosen).isEqualTo(LocalDate.of(2026, 11, 5))
        selected.onAppStop()
        t.advance(MINUTE * 10)
        selected.onAppStart()
        assertThat(selected.shown(today())).isEqualTo(chosen) // kept
        selected.onAppStop()
        t.advance(MINUTE * 30)
        selected.onAppStart()
        assertThat(selected.shown(today())).isNull() // back to today
    }

    @Test
    fun `SM-F-12 T416 never further back than History reaches, and next from yesterday is today`() = runTest {
        val selected = SelectedDay(t.dayClock)
        repeat(TodayViewModel.MAX_DAYS_BACK + 3) { selected.previous(today()) }
        assertThat(selected.shown(today())).isEqualTo(today().minusDays(TodayViewModel.MAX_DAYS_BACK.toLong()))
        repeat(TodayViewModel.MAX_DAYS_BACK - 1) { selected.next(today()) }
        assertThat(selected.shown(today())).isEqualTo(today().minusDays(1))
        selected.next(today())
        assertThat(selected.shown(today())).isNull()
    }

    @Test
    fun `SM-F-12 Today shows the chosen date, and the shared choice survives a new Today view model`() = runTest {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        val selected = SelectedDay(t.dayClock)
        todayViewModel(t, settings, selected).also { made += it }.previousDay().join()
        // Another screen and back: a new Today view model reads the same absolute date.
        val vm = todayViewModel(t, settings, selected).also { made += it }
        val s = withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { !it.loading } } }
        assertThat(s.day).isEqualTo("2026-11-06")
        assertThat(s.dayOffset).isEqualTo(1)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}
