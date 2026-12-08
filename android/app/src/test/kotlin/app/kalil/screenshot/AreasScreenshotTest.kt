package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.areas.MovementAreaScreen
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.TodaySamples
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 011 T610 (ux §4, A-26), 014 T676: the Water, Movement, Weight and Fasting areas — light/dark × en/he × 100/200 %. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AreasScreenshotTest {
    @Test
    fun waterArea() = captureMatrix("area_water") {
        // 014 T676 (FR-V23, ux §6): the glass, his cups, „עוד“, the day's drinks and the week against his goal.
        app.kalil.ui.areas.WaterAreaScreen(TodaySamples.drinks, DrinksActions())
    }

    @Test
    fun movementArea() = captureMatrix("area_movement", MATRIX.filter { it.fontScale == 1f }) {
        // 014 T677 (ux §8): the steps ring, the walk suggestion and the steps week against his goal (today on the right).
        MovementAreaScreen(MovementSamples.area, {}, {}, {}) { _, _, _, _ -> }
    }

    /** 014 T691 (ux §9): the fasting area — the ring clock in the eating window, the week, the rows, the pill. */
    @Test
    fun fastingArea() = captureMatrix("area_fasting") {
        app.kalil.ui.fasting.FastingAreaScreen(
            app.kalil.ui.fasting.FastingSamples.eating,
            app.kalil.ui.fasting.FastingAreaActions(),
        )
    }

    /** 014 T691: fasting — the running fast's editable times, today's pill dashed, „סיים צום“. */
    @Test
    fun fastingAreaFasting() = captureMatrix("area_fasting_fast", MATRIX.filter { it.fontScale == 1f }) {
        app.kalil.ui.fasting.FastingAreaScreen(
            app.kalil.ui.fasting.FastingSamples.fasting,
            app.kalil.ui.fasting.FastingAreaActions(),
        )
    }

    /** P5-07 (BUG-084): the Weight area had no golden — the chart, „שקילה“ and the weigh-ins with their signed days. */
    @Test
    fun weightArea() = captureMatrix("area_weight") {
        app.kalil.ui.areas.WeightAreaScreen(
            // 014 T676: the hero and the road from the first weigh-in to the goal.
            app.kalil.ui.progress.ProgressSamples.sample.copy(startKg = 94.0, goalShare = 0.2),
            listOf(
                app.kalil.data.entity.WeightEntryEntity("w1", 0, 0, logicalDay = "2026-11-07", kg = 91.4),
                app.kalil.data.entity.WeightEntryEntity("w2", 0, 0, logicalDay = "2026-11-05", kg = 91.8),
                app.kalil.data.entity.WeightEntryEntity("w3", 0, 0, logicalDay = "2026-11-03", kg = 92.1),
            ),
            onBack = {},
            onOpenChanges = {},
            onWeigh = {},
            onEdit = { _, _ -> },
            onDelete = {},
        )
    }
}
