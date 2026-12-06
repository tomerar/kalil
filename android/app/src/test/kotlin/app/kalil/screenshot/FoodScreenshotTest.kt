package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.food.FoodDayScreen
import app.kalil.ui.today.TodaySamples
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 011 T608 (ux §3, design-system §P): the Food area — light/dark × en/he × 100/200 %, today and a past day. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FoodScreenshotTest {
    @Test
    fun foodToday() = captureMatrix("food_today") { FoodDayScreen(TodaySamples.lunchtime) }

    /** 012 T629 (FR-W50, FR-W54): a 4-item Claude lunch as item rows under one group label. */
    @Test
    fun foodItemRows() = captureMatrix("food_item_rows") { FoodDayScreen(TodaySamples.itemRows) }

    /** 012 T629 (FR-W51, 011 mockup 4): the item editor — one item, ×½ ×1 ×2, „כל הארוחה (2 פריטים)“. */
    @Test
    fun itemEditor() = captureMatrix("food_item_editor") {
        androidx.compose.material3.Surface {
            app.kalil.ui.edit.EditEntryContent(
                app.kalil.ui.edit.EditEntrySamples.chickenItem,
                app.kalil.ui.edit.EditEntryActions(),
            )
        }
    }

    /** A past day: each meal header offers „העתק להיום“ (ux §13.6). */
    @Test
    fun foodPastDay() = captureMatrix("food_past_day", MATRIX.filter { it.fontScale == 1f }) {
        FoodDayScreen(TodaySamples.lunchtime.copy(dayOffset = 1, day = "2026-11-06"))
    }

    /** D-94 (T612a): a closed day — „היום סגור ✓ · פתח מחדש“ in place of „+ הוסף“, no FAB, no per-meal „+“. */
    @Test
    fun foodClosed() = captureMatrix("food_closed") {
        FoodDayScreen(TodaySamples.lunchtime.copy(dayState = app.kalil.core.day.DayStateKind.COMPLETE))
    }

    /**
     * D11-08 (owner 2026-12-04): a closed past day — the locked line, „העתק להיום“ on the meal headers; the rows' ⋮
     * offers only „פתח מחדש כדי לערוך“ and „העתק להיום“ (the menu itself: `D1108ClosedDayRowMenuTest`).
     */
    @Test
    fun foodClosedPastDay() = captureMatrix("food_closed_past_day", MATRIX.filter { it.fontScale == 1f }) {
        FoodDayScreen(
            TodaySamples.lunchtime.copy(
                dayOffset = 1,
                day = "2026-11-06",
                dayState = app.kalil.core.day.DayStateKind.COMPLETE,
            ),
        )
    }

    /**
     * D-94: home's Food card pill on a closed day reopens it. P5-04 (BUG-078): a closed day has no meal next step
     * (TodayRules.nextAction); P5-02 (BUG-080): at 200 % the pill sits under the card's text.
     */
    @Test
    fun homeClosed() = captureMatrix("home_closed") {
        app.kalil.ui.today.TodayScreen(
            TodaySamples.lunchtime.copy(
                dayState = app.kalil.core.day.DayStateKind.COMPLETE,
                nextAction = app.kalil.core.today.NextAction.None,
            ),
            {},
            movement = MovementSamples.week,
        )
    }
}
