package app.kalil.ui.claudemeal

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.add.ItemAmount
import app.kalil.ui.add.ReviewItem
import app.kalil.ui.add.ReviewPhase
import app.kalil.ui.add.ReviewUiState
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** 003 T352/T356: copy instead of share (the clipboard banner), and the Claude meal screens in Hebrew. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ClaudeClipboardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val t = TestDb()
    private val clipboard = ctx.getSystemService(ClipboardManager::class.java)

    @After fun close() = t.close()

    private val meal = "4 תפוחים — כ-380 קק״ל.\n```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[{\"name\":\"תפוח\"," +
        "\"kcal\":380,\"proteinG\":2,\"carbsG\":100,\"fatG\":1,\"confidence\":0.85}]}\n```"

    private fun store() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)) {
            File(ctx.cacheDir, "clip-${System.nanoTime()}.preferences_pb")
        },
    )

    private fun copy(text: String) = clipboard.setPrimaryClip(ClipData.newPlainText("Claude", text))

    private fun <T> real(block: suspend () -> T): T = runBlocking {
        withContext(Dispatchers.Default) { withTimeout(5_000) { block() } }
    }

    /** Waits for [check]'s offer state (the read runs on the view model's scope). */
    private fun ClaudeClipboardViewModel.settle(expectOffer: Boolean) = real {
        offer.first { (it != null) == expectOffer }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F05_U1 Hebrew - the banner and its two buttons`() {
        var imported = 0
        var declined = 0
        compose.setContent { KalilTheme { ClipboardOffer(onImport = { imported++ }, onDecline = { declined++ }) } }
        compose.onNodeWithText("יש ארוחה מ-Claude בלוח — לייבא?").assertIsDisplayed()
        compose.onNodeWithText("ייבא").performTouchInput { click() }
        compose.onNodeWithText("לא").performTouchInput { click() }
        assertThat(imported to declined).isEqualTo(1 to 1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F05_U2 Hebrew - review title, Claude's count, time and dropped items in words`() {
        val state = ClaudeMealUiState(
            loading = false,
            eatenAtMinute = 13 * 60 + 10,
            droppedCount = 1,
            review = ReviewUiState(
                phase = ReviewPhase.PROPOSED,
                description = "4 תפוחים באריזה",
                items = listOf(
                    ReviewItem(
                        app.kalil.core.food.NutritionItem("תפוח", 720.0, 380.0, 2.0, 100.0, 1.0, 0.85),
                        lowConfidence = false,
                        matchedLibraryId = null,
                        amount = ItemAmount(4.0, "piece"),
                    ),
                ),
            ),
        )
        compose.setContent { KalilTheme { ClaudeMealScreen(state, ClaudeMealActions()) } }
        compose.onNodeWithText("ארוחה מ-Claude").assertIsDisplayed()
        compose.onNodeWithText("יחידות", substring = true).assertIsDisplayed() // "4 יחידות", the number isolated
        compose.onNodeWithText("נאכל ב-13:10").assertIsDisplayed()
        compose.onNodeWithText("פריט לא נכלל", substring = true).assertIsDisplayed()
        compose.onNodeWithText("אשר", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F05_B3 Hebrew - every problem says what happened and offers manual entry or Claude`() {
        var problem by androidx.compose.runtime.mutableStateOf(ClaudeMealProblem.NO_BLOCK)
        var manual = 0
        var claude = 0
        compose.setContent {
            KalilTheme {
                ClaudeMealScreen(
                    ClaudeMealUiState(loading = false, problem = problem),
                    ClaudeMealActions(onManual = { manual++ }, onOpenClaude = { claude++ }),
                )
            }
        }
        compose.onNodeWithText("בתשובה הזו אין ארוחה לשמירה").assertIsDisplayed()
        compose.onNodeWithText("הזנה ידנית").performTouchInput { click() }
        compose.onNodeWithText("פתח את Claude").performTouchInput { click() }
        assertThat(manual to claude).isEqualTo(1 to 1)
        mapOf(
            ClaudeMealProblem.LINK_ONLY to "שותף קישור לשיחה",
            ClaudeMealProblem.CUT_OFF to "התשובה נחתכה",
            ClaudeMealProblem.NO_ITEMS to "אין פריטים שאפשר לשמור",
            ClaudeMealProblem.NEWER_VERSION to "צריך לעדכן את קליל",
            ClaudeMealProblem.ALREADY_ADDED to "כבר הוספת את הארוחה הזו",
            ClaudeMealProblem.NOTHING to "אין כאן מה לייבא",
        ).forEach { (p, title) ->
            compose.runOnIdle { problem = p }
            compose.onNodeWithText(title).assertIsDisplayed()
            if (p == ClaudeMealProblem.ALREADY_ADDED) compose.onNodeWithText("הוסף שוב").assertIsDisplayed()
        }
    }
}
