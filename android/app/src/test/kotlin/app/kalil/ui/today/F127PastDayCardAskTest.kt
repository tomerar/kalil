package app.kalil.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.data.repo.DayStatusRepository
import app.kalil.ui.daylock.DayLockViewModel
import app.kalil.ui.daylock.LocalDayLockHost
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * F1-27 (H4-6, D-94, ux §2.3): on a closed earlier day home's past-day card „Add a meal to this day“ asks
 * „היום סגור. לפתוח ולהוסיף?“ first, as the Food card's „+ הוסף“ does — it never opens manual entry past the lock.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F127PastDayCardAskTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    @Test
    fun `F127 the past-day card on a closed day asks first and opens nothing`() {
        val asks = rig.food.changes.dayLockAsks
        val host = DayLockViewModel(asks, DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock))
        val past = TodaySamples.lunchtime.copy(dayOffset = 1, day = "2026-11-06", dayState = DayStateKind.COMPLETE)
        var manual: String? = null
        compose.setContent {
            KalilTheme {
                CompositionLocalProvider(LocalDayLockHost provides host) {
                    TodayScreen(past, {}, onAddToDay = { d, _ -> manual = d })
                }
            }
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Add a meal to this day"))
        compose.onNodeWithText("Add a meal to this day").performClick()
        compose.waitForIdle()
        assertThat(manual).isNull()
        assertThat(asks.ask.value?.day).isEqualTo("2026-11-06")
    }
}
