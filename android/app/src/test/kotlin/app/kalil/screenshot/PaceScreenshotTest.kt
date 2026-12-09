package app.kalil.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.target.GoalDate
import app.kalil.core.trend.Pace
import app.kalil.ui.progress.GoalDateLines
import app.kalil.ui.progress.ProgressUiState
import app.kalil.ui.progress.Summary
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 015 T709 (FR-D21…D23, A-30): Progress › Weight's four tiles with „קצב“ and the line under the chart in every
 * [GoalDate] state, plus the too-fast line (light; Hebrew for all, English for the date).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PaceScreenshotTest {
    private val today = LocalDate.of(2026, 12, 7)
    private val known = Pace.Known(-0.47, -0.52, 90.1, today.minusDays(1))
    private val base = ProgressUiState(
        loading = false,
        trend = listOf(90.6, 90.1),
        latestTrendKg = 90.1,
        change7Kg = -0.4,
        change30Kg = -1.9,
        goalKg = 85.0,
        today = today,
        pace = known,
    )
    private val hebrew = MATRIX.filter { !it.dark && it.hebrew && it.fontScale == 1f }
    private val english = MATRIX.filter { !it.dark && !it.hebrew && it.fontScale == 1f }

    private fun capture(name: String, state: ProgressUiState, variants: List<ScreenshotVariant> = hebrew) =
        captureMatrix("progress_pace_$name", variants) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Summary(state)
                GoalDateLines(state)
            }
        }

    @Test
    fun onDate() = capture(
        "on_date",
        base.copy(goalDate = GoalDate.OnDate(LocalDate.of(2027, 3, 14), 10.4, false, 5.1, 0.49)),
        hebrew + english,
    )

    @Test
    fun far() = capture("far", base.copy(goalDate = GoalDate.Far))

    @Test
    fun notDown() = capture("not_down", base.copy(pace = known.copy(kgPerWeek = 0.05), goalDate = GoalDate.NotDown))

    @Test
    fun notEnough() = capture("not_enough", base.copy(pace = Pace.NotEnough(2, 6), goalDate = GoalDate.NotEnough(2, 6)))

    @Test
    fun reached() = capture("reached", base.copy(goalDate = GoalDate.Reached))

    @Test
    fun tooFast() = capture(
        "too_fast",
        base.copy(
            pace = known.copy(kgPerWeek = -1.3, percentPerWeek = -1.44),
            goalDate = GoalDate.OnDate(LocalDate.of(2027, 1, 24), 6.5, true, 5.1, 0.78),
            paceTooFast = true,
        ),
    )
}
