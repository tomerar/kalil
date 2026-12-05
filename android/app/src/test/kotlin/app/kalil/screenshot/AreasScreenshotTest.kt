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
        AreaScaffold(R.string.area_water, {}, {}) {
            item { DayHeader(TodaySamples.drinks, {}, {}, withKcal = false) }
            item { DrinksCard(TodaySamples.drinks, DrinksActions()) }
        }
    }

    @Test
    fun movementArea() = captureMatrix("area_movement", MATRIX.filter { it.fontScale == 1f }) {
        MovementAreaScreen(MovementSamples.week, {}, {}, {}) { _, _, _, _ -> }
    }
}
