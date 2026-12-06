package app.kalil.screenshot

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.ui.settings.HealthSettingsContent
import app.kalil.ui.settings.WatchWorkoutsUi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 012 (mockups 1 and 3): Settings › Health & watch and Movement's watch rows — light/dark × en/he × 100/200 %. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WatchScreenshotTest {
    /** T624 (FR-W01, A-13): weight as before, the workouts switch on with its status line, the rationale line. */
    @Test
    fun healthSettings() = captureMatrix("settings_health") {
        androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
            HealthSettingsContent(
                available = true,
                enabled = true,
                onToggle = {},
                watch = WatchWorkoutsUi(
                    available = true,
                    on = true,
                    last = WatchSamples.run,
                    today = LocalDate.parse("2026-11-07"),
                    zone = ZoneId.of("Asia/Bangkok"),
                ),
            )
        }
    }

    /** T625 (FR-W12, mockup 3): the workouts card — a watch run with its mark and start time above a typed gym. */
    @Test
    fun watchWorkoutRows() = captureMatrix("workouts_card_watch") {
        app.kalil.ui.movement.WorkoutsCard(
            app.kalil.ui.movement.MovementUi(
                summary = MovementSamples.week.summary,
                recent = listOf(WatchSamples.run, WatchSamples.gym),
                zone = WatchSamples.zone,
            ),
        )
    }
}

/** A watch run this morning (07:10 Bangkok, 32 min, 5.1 km) and a typed gym yesterday. */
object WatchSamples {
    val run = WorkoutLogEntity(
        "hc-a",
        Instant.parse("2026-11-07T00:10:00Z").toEpochMilli(),
        0,
        null,
        "2026-11-07",
        WorkoutType.RUN,
        32,
        5_100,
        null,
        MeasureSource.HEALTH_CONNECT,
    )
    val gym = WorkoutLogEntity("g", 0, 0, null, "2026-11-06", WorkoutType.GYM, 45)
    val zone: ZoneId = ZoneId.of("Asia/Bangkok")
}
