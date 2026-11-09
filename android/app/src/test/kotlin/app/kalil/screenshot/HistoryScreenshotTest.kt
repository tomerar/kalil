package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.history.DayMark
import app.kalil.core.history.DayRow
import app.kalil.ui.diary.DiaryScreen
import app.kalil.ui.diary.HistoryUiState
import app.kalil.ui.diary.MonthCalendar
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/** T416 History: the Diary day list and the month calendar across the matrix (light/dark × en/he × 100/200 %). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HistoryScreenshotTest {
    private val today = LocalDate.of(2026, 11, 7)
    private val rows = listOf(
        DayRow(LocalDate.of(2026, 11, 7), 1130, 1950, DayMark.LOGGED),
        DayRow(LocalDate.of(2026, 11, 6), 1890, 1950, DayMark.COMPLETE),
        DayRow(LocalDate.of(2026, 11, 5), 1720, 1950, DayMark.COMPLETE),
        DayRow(LocalDate.of(2026, 11, 3), 640, 1950, DayMark.LOGGED),
        DayRow(LocalDate.of(2026, 11, 1), 2105, 2000, DayMark.COMPLETE),
    )
    private val state = HistoryUiState(false, today, today.minusYears(1), rows, rows.associate { it.day to it.mark })

    @Test
    fun diaryList() = captureMatrix("history_diary") { DiaryScreen(state, onOpen = {}) }

    @Test
    fun monthCalendar() = captureMatrix("history_calendar") {
        MonthCalendar(
            month = YearMonth.of(2026, 11),
            marks = state.marks,
            today = today,
            oldest = state.oldest!!,
            shown = LocalDate.of(2026, 11, 5),
            onMonth = {},
            onOpen = {},
        )
    }
}
