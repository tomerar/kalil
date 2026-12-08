package app.kalil.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.layout.LifeMode
import app.kalil.core.layout.Spotlight
import app.kalil.core.model.MealSlot
import app.kalil.core.today.NextAction
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.areas.WaterAreaScreen
import app.kalil.ui.more.MORE_ROWS
import app.kalil.ui.more.MoreItem
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import app.kalil.ui.more.moreTag
import app.kalil.ui.more.moreTiles
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.progress.PROGRESS_LIST_TAG
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.progress.ProgressScreen
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import app.kalil.ui.today.todayLayoutOf
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * BUG-193 (acceptance #19, 014 SC-V8): the `screen-map.md` §3 rows no test tapped yet — each at its 1.9.4 tap count,
 * from the tab's own screen. [ScreenMapLedgerTest] names the test for every other row.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BUG193ScreenMapTapsTest {
    @get:Rule val compose = createComposeRule()

    private fun str(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    @Test
    fun `T6 T11 life mode - the header chip is one tap, the menu's Life mode two`() {
        var life = 0
        compose.setContent {
            KalilTheme {
                TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.TRAVEL), {}, onOpenLifeMode = { life++ })
            }
        }
        compose.onNode(hasText(str(app.kalil.ui.lifemode.modeName(LifeMode.TRAVEL))) and hasClickAction())
            .performClick()
        assertThat(life).isEqualTo(1)
        compose.onNodeWithContentDescription(str(R.string.cd_avatar_menu)).performClick()
        compose.onNodeWithText(str(R.string.life_mode_menu)).performClick()
        assertThat(life).isEqualTo(2)
    }

    @Test
    fun `T32 the spotlight - a meal's Snap, a workout's Log and the quick exercise's Done, one tap each`() {
        val state = TodaySamples.lunchtime.copy(nextAction = NextAction.None)
        val captured = mutableListOf<Pair<CaptureMethod, MealSlot?>>()
        var micro = 0
        var spot by androidx.compose.runtime.mutableStateOf<Spotlight>(Spotlight.MealWindow(MealSlot.LUNCH))
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    state,
                    {},
                    onCapture = { m, s -> captured += m to s },
                    onMicroDone = { micro++ },
                    layout = todayLayoutOf(state, MovementUi(), MINUTE_1230, 1f).copy(spotlight = spot),
                )
            }
        }
        compose.onNodeWithText(str(R.string.action_snap)).performScrollTo().performClick()
        assertThat(captured).containsExactly(CaptureMethod.CLAUDE to MealSlot.LUNCH)
        spot = Spotlight.Workout
        compose.onNode(hasText(str(R.string.tile_log)) and hasClickAction()).performScrollTo().performClick()
        assertThat(captured.last()).isEqualTo(CaptureMethod.WORKOUT to null)
        spot = Spotlight.MicroWorkout
        compose.onNodeWithContentDescription(
            str(R.string.a11y_pair).format(str(R.string.micro_title), str(R.string.micro_done)),
        ).performScrollTo().performClick()
        assertThat(micro).isEqualTo(1)
        assertThat(captured).hasSize(2)
    }

    @Test
    fun `T31 a day ahead - Back to today is one tap`() {
        var today = 0
        compose.setContent {
            KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(dayOffset = -1), {}, onToday = { today++ }) }
        }
        compose.onNode(hasText(str(R.string.ahead_day_today)) and hasClickAction()).performScrollTo().performClick()
        assertThat(today).isEqualTo(1)
    }

    @Test
    fun `P8 P15 Progress - Switch to maintenance is one tap, the week's summary is one topic tap away`() {
        val opened = mutableListOf<String>()
        compose.setContent {
            KalilTheme {
                ProgressScreen(
                    ProgressSamples.sample.copy(proposeMaintenance = true),
                    onLogWeight = {},
                    onMaintenance = { opened += "maintenance" },
                    weekly = app.kalil.ui.progress.WeeklyReviewUi(
                        "2026-11-01",
                        app.kalil.core.coach.WeeklyStats(5, 1900, 4, 110, 6, "2/3", 7000, -0.4),
                        null,
                    ),
                )
            }
        }
        val list = compose.onNodeWithTag(PROGRESS_LIST_TAG)
        list.performScrollToNode(hasText(str(R.string.progress_maintenance_switch)))
        compose.onNodeWithText(str(R.string.progress_maintenance_switch)).performClick()
        assertThat(opened).containsExactly("maintenance")
        list.performScrollToNode(hasText("Calories"))
        compose.onNodeWithText("Calories").performClick()
        list.performScrollToNode(hasText("Days logged: 5 of 7"))
    }

    @Test
    fun `M1 to M12 More - every tile and row opens its own place in one tap`() {
        val opened = mutableListOf<MoreItem>()
        val ui = MoreUi(claude = true, claudeUnread = true, med = true)
        compose.setContent { KalilTheme { MoreScreen(ui) { opened += it } } }
        val all = (moreTiles(ui) + MORE_ROWS).filter { it != MoreItem.PAST_FASTS } // M13: a sheet (T678)
        all.forEach { compose.onNodeWithTag(moreTag(it)).performScrollTo().performClick() }
        assertThat(opened).containsExactlyElementsIn(all).inOrder()
        assertThat(opened).containsAtLeast(MoreItem.CLAUDE, MoreItem.MED, MoreItem.WEIGHT, MoreItem.DELETED)
    }

    @Test
    fun `W9 Water area - the header's previous and next day, one tap each`() {
        val days = mutableListOf<Int>()
        compose.setContent {
            KalilTheme {
                WaterAreaScreen(
                    TodaySamples.drinks.copy(dayOffset = 1),
                    DrinksActions(),
                    onPreviousDay = { days += -1 },
                    onNextDay = { days += 1 },
                )
            }
        }
        compose.onNode(hasContentDescription(str(R.string.cd_previous_day)) and hasClickAction()).performClick()
        compose.onNode(hasContentDescription(str(R.string.cd_next_day)) and hasClickAction()).performClick()
        assertThat(days).containsExactly(-1, 1).inOrder()
    }

    private companion object {
        const val MINUTE_1230 = 750
    }
}
