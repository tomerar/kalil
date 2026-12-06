package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.areas.AreaScaffold
import app.kalil.ui.areas.MovementAreaScreen
import app.kalil.ui.food.DayHeader
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.DrinksCard
import app.kalil.ui.today.TodaySamples
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 011 T610 (ux §4, A-26): the Water and Movement areas — light/dark × en/he × 100/200 %. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AreasScreenshotTest {
    @Test
    fun waterArea() = captureMatrix("area_water") {
        // 013 A-3: as WaterAreaRoute draws it — the WATER companion at the title's start.
        AreaScaffold(R.string.area_water, {}, {}, bubble = app.kalil.ui.components.BubbleKind.WATER) {
            item { DayHeader(TodaySamples.drinks, {}, {}, withKcal = false) }
            item { DrinksCard(TodaySamples.drinks, DrinksActions()) }
        }
    }

    @Test
    fun movementArea() = captureMatrix("area_movement", MATRIX.filter { it.fontScale == 1f }) {
        MovementAreaScreen(MovementSamples.week, {}, {}, {}) { _, _, _, _ -> }
    }

    /** P5-07 (BUG-084): the Weight area had no golden — the chart, „שקילה“ and the weigh-ins with their signed days. */
    @Test
    fun weightArea() = captureMatrix("area_weight") {
        app.kalil.ui.areas.WeightAreaScreen(
            app.kalil.ui.progress.ProgressSamples.sample,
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
