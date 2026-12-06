package app.kalil.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.history.DayHistory
import app.kalil.core.history.DayMark
import app.kalil.core.history.DayRow
import app.kalil.data.dao.TargetHistoryDao
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.domain.CurrentTarget
import app.kalil.ui.today.SelectedDay
import app.kalil.ui.today.TodayViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** T416 History: the Diary tab's day list and the calendar's dots. */
data class HistoryUiState(
    val loading: Boolean = true,
    /** The logical day History was opened on (the calendar's last openable day). */
    val today: LocalDate? = null,
    /** The oldest day ‹ and the calendar reach (TodayViewModel.MAX_DAYS_BACK). */
    val oldest: LocalDate? = null,
    /** Days with logging, newest first. */
    val rows: List<DayRow> = emptyList(),
    val marks: Map<LocalDate, DayMark> = emptyMap(),
)

/**
 * T416 (US-L8, L9): every day's totals from ONE Room query ([FoodRepository.observeDayTotals]); the mark and each
 * day's target come from `:core` (DayHistory, DayTarget). Opening a day sets the app's [SelectedDay]: Today shows it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel
    @Inject
    constructor(
        private val clock: DayClock,
        food: FoodRepository,
        profiles: ProfileRepository,
        weights: WeightRepository,
        targetHistory: TargetHistoryDao,
        private val selectedDay: SelectedDay,
    ) : ViewModel() {
        val state: StateFlow<HistoryUiState> = flow { emit(LocalDate.parse(clock.today())) }.flatMapLatest { today ->
            val oldest = today.minusDays(TodayViewModel.MAX_DAYS_BACK.toLong())
            combine(
                food.observeDayTotals(oldest.toString()),
                profiles.observe(),
                weights.observeLatest(),
                targetHistory.observeAll(),
            ) { totals, profile, weight, history ->
                // F1-36c (H4-13): the clock's day at each update — History may stay open across 04:00.
                val now = LocalDate.parse(clock.today()).coerceAtLeast(today)
                val rows = DayHistory.rows(totals, now, clock.nowMillis()) { day ->
                    profile?.let { CurrentTarget.kcal(it, weight?.kg, day.toString(), history) } ?: 0
                }
                HistoryUiState(false, now, oldest, rows, rows.associate { it.day to it.mark })
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), HistoryUiState())

        /**
         * Today shows [day] (today itself = back to today). F1-36c: against the clock's day now, never the one History
         * was opened on — a pick made on yesterday's "today" would be over at once (home showed today, not [day]).
         */
        fun open(day: LocalDate) {
            if (state.value.today == null) return
            viewModelScope.launch { selectedDay.jumpTo(day, LocalDate.parse(clock.today())) }
        }

        private companion object {
            const val STOP_TIMEOUT = 5_000L
        }
    }
