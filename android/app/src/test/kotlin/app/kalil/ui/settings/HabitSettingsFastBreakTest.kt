package app.kalil.ui.settings

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastingMode
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 004 T445 / B9: Settings › Habits — "food and drinks under N kcal don't end the fast" (0 = strict, 20, 50). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HabitSettingsFastBreakTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `B9 the fast threshold row offers strict, 20 and 50 kcal with plain copy`() {
        var picked: Int? = null
        compose.setContent {
            KalilTheme {
                HabitSettingsContent(
                    emptyList(),
                    FastingPlan(FastingMode.INTERMITTENT, 12 * 60, 20 * 60),
                    {},
                    showMeals = false,
                    fastBreakKcal = 20,
                    onFastBreak = { picked = it },
                    onPlan = { _, _ -> },
                )
            }
        }
        compose.onNodeWithText("Under 20 kcal").assertIsSelected()
        compose.onNodeWithText("Food and drinks under this amount", substring = true).assertExists()
        compose.onNodeWithText("Anything ends it").performClick()
        assertThat(picked).isEqualTo(0)
        compose.onNodeWithText("Under 50 kcal").performClick()
        assertThat(picked).isEqualTo(50)
    }

    @Test
    fun `B9 a cut-off plan has no fast to break - no threshold row`() {
        compose.setContent {
            KalilTheme {
                HabitSettingsContent(
                    emptyList(),
                    FastingPlan(FastingMode.CUTOFF, cutoffMin = 21 * 60),
                    {},
                    showMeals = false,
                    onPlan = { _, _ -> },
                )
            }
        }
        compose.onNodeWithText("Anything ends it").assertDoesNotExist()
    }
}
