package app.kalil.ui.claudemeal

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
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
import org.robolectric.annotation.Config
import java.io.File

/**
 * T408 Past days (L9 part): on an earlier day shown on Today, Claude (snap or paste), barcode and the add sheet log
 * onto that day; the Claude review says which day. Today = Sat 2026-11-07, the earlier day = Thu 2026-11-05.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T408PastDayImportTest {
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
        "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"slot\":\"breakfast\",\"time\":\"08:15\"," +
            "\"items\":[{\"name\":\"ביצה\",\"kcal\":144,\"proteinG\":12," +
            "\"carbsG\":1,\"fatG\":10,\"confidence\":0.9}]}\n```"

    private fun claudeVm(day: String?): ClaudeMealViewModel {
        val settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = scope) {
                    File(tmp.newFolder(), "s.preferences_pb")
                },
            )
        val inbox = ClaudeMealInbox().apply {
            put(eggs)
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
    fun `T408 L9 a Claude meal shared for an earlier day lands on that day, and the review says so`() {
        val vm = claudeVm("2026-11-05")
        compose.setContent {
            KalilTheme {
                val s = vm.state.collectAsStateWithLifecycle().value
                ClaudeMealScreen(s, ClaudeMealActions())
            }
        }
        compose.eventually { runCatching { compose.onNodeWithText("For Nov 5, 2026").assertExists() }.isSuccess }
        compose.onNodeWithText("I ate it just now").assertDoesNotExist()
        compose.runOnIdle { vm.confirm("Oil") }
        compose.eventually { runBlocking { t.db.foodEntryDao().all() }.isNotEmpty() }
        val e = runBlocking { t.db.foodEntryDao().all() }.single()
        assertThat(e.logicalDay).isEqualTo("2026-11-05")
        assertThat(e.mealSlot).isEqualTo(MealSlot.BREAKFAST)
    }

    @Test
    fun `T408 L9 without an earlier day the Claude meal stays at its own time today`() {
        val vm = claudeVm(null)
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        compose.runOnIdle { vm.confirm("Oil") }
        compose.eventually { runBlocking { t.db.foodEntryDao().all() }.isNotEmpty() }
        assertThat(runBlocking { t.db.foodEntryDao().all() }.single().logicalDay).isEqualTo("2026-11-07")
    }

    @Test
    fun `T408 L9 a barcode logged for an earlier day lands on that day`() {
        val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
        val e = runBlocking {
            val p = library.saveProduct("729", "Cottage", LibraryComponent("Cottage", 100.0, 95.0, 11.0, 3.0, 5.0))
            food.get(library.logAmount(p.id, 150.0, MealSlot.LUNCH, day = "2026-11-05")!!.entryId)!!
        }
        assertThat(e.entry.logicalDay).isEqualTo("2026-11-05")
        assertThat(e.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `T408 L9 on an earlier day Today hands Claude, paste, barcode and the add sheet the day`() {
        val asked = mutableListOf<Triple<CaptureMethod, MealSlot?, String>>()
        var manual: String? = null
        // 011 T611: the meal's "+" is in Food; the past-day card stays on home.
        val homeShown = androidx.compose.runtime.mutableStateOf(false)
        val past = TodaySamples.lunchtime.copy(dayOffset = 2, day = "2026-11-05")
        compose.setContent {
            KalilTheme {
                if (homeShown.value) {
                    TodayScreen(past, {}, onAddToDay = { d, _ -> manual = d })
                } else {
                    app.kalil.ui.food.FoodDayScreen(
                        past,
                        onCaptureOnDay = { m, s, d -> asked += Triple(m, s, d) },
                        onAddToDay = { d, _ -> manual = d },
                    )
                }
            }
        }
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(hasText("Lunch"))
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Add to Lunch")).performClick()
        assertThat(asked.single()).isEqualTo(Triple(CaptureMethod.FAVORITE, MealSlot.LUNCH, "2026-11-05"))
        compose.runOnIdle { homeShown.value = true }
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(hasText("Add a meal to this day"))
        compose.onNodeWithText("Add a meal to this day").performClick()
        assertThat(manual).isEqualTo("2026-11-05") // the past-day card stays manual entry (re-audit E-10)
    }
}
