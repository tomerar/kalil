package app.kalil.ui.claudemeal

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvents
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/** 007 FR-M06 / A-23 (T523): „הזנה ידנית“ on the Claude problem screen opens manual entry for the same meal and day. */
@RunWith(AndroidJUnit4::class)
class F37ClaudeManualRouteTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After fun close() {
        scope.cancel()
        t.close()
    }

    private val eggs =
        "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"slot\":\"breakfast\"," +
            "\"items\":[{\"name\":\"ביצה\",\"kcal\":144,\"proteinG\":12," +
            "\"carbsG\":1,\"fatG\":10,\"confidence\":0.9}]}\n```"

    private fun claudeVm(text: String, slot: String?, day: String?): ClaudeMealViewModel {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") },
        )
        val inbox = ClaudeMealInbox().apply {
            put(text)
            mealHint(slot, t.clock.millis())
            dayHint(day, t.clock.millis())
        }
        return ClaudeMealViewModel(
            SavedStateHandle(),
            inbox,
            food,
            settings,
            t.dayClock,
            UndoEvents(),
            app.kalil.claude.testSnapLoop(),
        )
    }

    @Test
    fun `F37 FR-M06 the problem screen's manual entry keeps the meal he chose and the day`() {
        val vm = claudeVm("just some words, no block", "DINNER", "2026-11-05")
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        compose.eventually { vm.state.value.problem != null }
        assertThat(vm.manualTarget()).isEqualTo(MealSlot.DINNER to "2026-11-05")
        assertThat(runBlocking { t.db.foodEntryDao().all() }).isEmpty() // nothing from Claude is written
    }

    @Test
    fun `A-23 with a review on screen, manual entry goes to the review's meal`() {
        val vm = claudeVm(eggs, "DINNER", null)
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        compose.eventually { !vm.state.value.loading && vm.state.value.review.items.isNotEmpty() }
        assertThat(vm.manualTarget()).isEqualTo(MealSlot.BREAKFAST to null)
    }

    @Test
    fun `F39_B1 Paste with a clip that is no Kalil block - the 1_3 no-block screen, nothing written`() {
        val vm = claudeVm("a grocery list, not a meal", null, null)
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        compose.eventually { vm.state.value.problem != null }
        assertThat(vm.state.value.problem).isEqualTo(ClaudeMealProblem.NO_BLOCK)
        assertThat(runBlocking { t.db.foodEntryDao().all() }).isEmpty()
    }
}
