package app.kalil.ui.claudemeal

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.claude.ClaudeUpdate
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvents
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** T419 fixes B on the Claude meal screen: D4-03 ("Open it" on the already-added screen), FT-08, FT-21. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ClaudeT419FixesTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val settings = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) {
            File(ctx.cacheDir, "c419-${System.nanoTime()}.preferences_pb")
        },
    )

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        scope.cancel()
        t.close()
    }

    private val apples =
        "כ-380 קק״ל.\n```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[" +
            """{"name":"תפוח","qty":4,"unit":"piece","grams":720,"kcal":380,""" +
            """"proteinG":2,"carbsG":100,"fatG":1,"confidence":0.85}""" +
            "],\"notes\":\"הנחה\"}\n```"

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    private fun vm(text: String) = ClaudeMealViewModel(
        SavedStateHandle(),
        ClaudeMealInbox().apply { put(text) },
        food,
        settings,
        t.dayClock,
        UndoEvents(),
        app.kalil.claude.testSnapLoop(),
    ).also { vm -> real { vm.state.first { !it.loading } } }

    @Test
    fun `D4-03 the already-added screen opens the meal it was added as - Open it, then add again as the other way`() {
        val first = vm(apples)
        first.confirm("Oil")
        real { first.state.first { it.review.done } }
        val added = real { t.db.foodEntryDao().all().single() }.id

        val again = vm(apples)
        assertThat(again.state.value.problem).isEqualTo(ClaudeMealProblem.ALREADY_ADDED)
        assertThat(again.state.value.existingEntryId).isEqualTo(added)

        var opened: String? = null
        var addedAgain = false
        val shown = again.state.value
        compose.setContent {
            KalilTheme {
                ClaudeMealScreen(
                    shown,
                    ClaudeMealActions(
                        onAddAnyway = { addedAgain = true },
                        onOpenExisting = shown.existingEntryId?.let { id -> { opened = id } },
                    ),
                )
            }
        }
        // P10: one tap to the meal
        compose.onNode(hasText("Open the meal you saved") and hasClickAction()).performClick()
        assertThat(opened).isEqualTo(added)
        compose.onNode(hasText("Add it again") and hasClickAction()).assertExists()
        assertThat(addedAgain).isFalse()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `D4-03 FT2-12 Hebrew at 200 percent - פתח את הארוחה ששמרת is the first button`() {
        compose.setContent {
            KalilTheme {
                ClaudeMealScreen(
                    ClaudeMealUiState(
                        loading = false,
                        problem = ClaudeMealProblem.ALREADY_ADDED,
                        existingEntryId = "e1",
                    ),
                    ClaudeMealActions(onOpenExisting = {}),
                )
            }
        }
        compose.onNode(hasText("פתח את הארוחה ששמרת") and hasClickAction()).assertExists()
    }

    @Test
    fun `D4-03 an old import with no known meal shows no Open it button`() {
        compose.setContent {
            KalilTheme {
                ClaudeMealScreen(
                    ClaudeMealUiState(loading = false, problem = ClaudeMealProblem.ALREADY_ADDED),
                    ClaudeMealActions(),
                )
            }
        }
        compose.onNodeWithText("Open the meal you saved").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FT-08 Hebrew - water and beer ask about the same drink, not the same water`() {
        val state = ClaudeMealUiState(loading = false, drinkLinks = mapOf("beer" to "w1"))
        compose.setContent { KalilTheme { ClaudeMealScreen(state, ClaudeMealActions()) } }
        compose.onNodeWithText("כבר רשמת בירה. זה אותו משקה?").assertExists()
        compose.onNodeWithText("כן, אותו משקה").assertExists()
        compose.onNodeWithText("לא, משקה נוסף").assertExists()
    }

    @Test
    fun `FT-08 English - Is this the same coffee`() {
        val state = ClaudeMealUiState(loading = false, drinkLinks = mapOf("coffee" to "w1"))
        compose.setContent { KalilTheme { ClaudeMealScreen(state, ClaudeMealActions()) } }
        compose.onNodeWithText("You already logged coffee. Is this the same coffee?").assertExists()
        compose.onNodeWithText("Yes, the same coffee").assertExists()
        compose.onNodeWithText("No, another coffee").assertExists()
    }

    @Test
    fun `FT-21 the Claude diff names the meal it updates - meal, day and time`() {
        val update = ClaudeUpdateUi(
            entryId = "e1",
            expectedUpdatedAt = 1,
            kcalBefore = 380,
            time = "13:10",
            otherDay = null,
            default = ClaudeUpdate.Action.REPLACE,
            slot = MealSlot.LUNCH,
            day = "2026-11-07",
        )
        compose.setContent {
            KalilTheme { ClaudeMealScreen(ClaudeMealUiState(loading = false, update = update), ClaudeMealActions()) }
        }
        compose.onNodeWithText("Meal being updated: Lunch ·", substring = true).assertExists()
        compose.onNodeWithText("13:10", substring = true).assertExists()
    }
}
