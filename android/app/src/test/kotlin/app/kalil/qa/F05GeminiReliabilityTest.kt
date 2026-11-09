package app.kalil.qa

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.ai.AiFailure
import app.kalil.ai.AiResult
import app.kalil.ai.FatalReason
import app.kalil.core.ai.AiFailureKind
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot
import app.kalil.food.AnalysisService
import app.kalil.food.AnalyzeOutcome
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.ui.settings.AiSettingsUiState
import app.kalil.ui.settings.AiTest
import app.kalil.ui.settings.TestResult
import app.kalil.ui.settings.testResult
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 003 T333/T335 (G6, G8): the settings test names each kind; the photo queue retries only transient ones. */
@RunWith(AndroidJUnit4::class)
class F05GeminiReliabilityTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private fun fail(kind: AiFailureKind, code: Int? = null, status: String? = null) =
        AiFailure(kind, "gemini-3.5-flash-lite", code, status, "", 2_000)

    private fun result(kind: AiFailureKind): AiResult<Nothing> =
        app.kalil.ai.GeminiProvider.failure(fail(kind))

    @Before fun wm() = WorkManagerTestInitHelper.initializeTestWorkManager(
        ApplicationProvider.getApplicationContext(),
        Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
    )

    @Test
    fun `F20_B5 every failure kind has its own test result - never "no internet" for a quota`() {
        assertThat(testResult(null)).isEqualTo(AiTest.TIMEOUT) // the 25 s limit hit
        mapOf(
            AiFailureKind.TIMEOUT to AiTest.TIMEOUT,
            AiFailureKind.NO_NETWORK to AiTest.NO_NETWORK,
            AiFailureKind.QUOTA_TODAY to AiTest.QUOTA_TODAY,
            AiFailureKind.RATE_LIMIT to AiTest.RATE_LIMIT,
            AiFailureKind.SERVER to AiTest.SERVER,
            AiFailureKind.NOT_IN_FREE_TIER to AiTest.NOT_IN_FREE_TIER,
            AiFailureKind.MODEL_NOT_FOUND to AiTest.MODEL_NOT_FOUND,
            AiFailureKind.BAD_KEY to AiTest.BAD_KEY,
            AiFailureKind.BAD_REQUEST to AiTest.BAD_REQUEST,
        ).forEach { (kind, expected) -> assertThat(testResult(result(kind))).isEqualTo(expected) }
        assertThat(testResult(AiResult.Fatal(FatalReason.NO_KEY))).isEqualTo(AiTest.NO_KEY)
        // Review M4: an answer that came back but couldn't be read is not "works".
        assertThat(
            testResult(AiResult.Ok(app.kalil.ai.FoodAnalysis.Invalid("truncated"))),
        ).isEqualTo(AiTest.BAD_REQUEST)
    }

    @Test
    @Config(qualifiers = "iw")
    fun `F20_I3 while it runs - seconds shown and the button waits (one test at a time)`() {
        compose.setContent {
            KalilTheme { TestResult(AiSettingsUiState(keySet = true, test = AiTest.RUNNING, testSeconds = 7), {}) }
        }
        compose.onNodeWithText("בודק… 7 שנ׳").assertExists()
        compose.onNodeWithText("בדוק שזה עובד").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "iw")
    fun `F20_B6 quota today - the plain reason, a retry, and the details line (kind, HTTP, Google status, seconds)`() {
        compose.setContent {
            KalilTheme {
                TestResult(
                    AiSettingsUiState(
                        keySet = true,
                        test = AiTest.QUOTA_TODAY,
                        testSeconds = 2,
                        testDetails = fail(AiFailureKind.QUOTA_TODAY, 429, "RESOURCE_EXHAUSTED").details(),
                    ),
                    {},
                )
            }
        }
        compose.onNodeWithText("השימוש החינמי של היום נגמר", substring = true).assertExists()
        compose.onNodeWithText("פרטים: QUOTA_TODAY · HTTP 429 · RESOURCE_EXHAUSTED · 2 שנ׳").assertExists()
        compose.onNodeWithText("נסה שוב").assertExists()
    }

    @Test
    fun `F20_G5 a fallback model took over - said plainly with its name`() {
        compose.setContent {
            KalilTheme {
                val state = AiSettingsUiState(keySet = true, test = AiTest.OK, switchedTo = "gemini-flash-lite-latest")
                TestResult(state, {})
            }
        }
        compose.onNodeWithText("now using gemini-flash-lite-latest", substring = true).assertExists()
    }

    @Test
    fun `F05_B11 photo queue - transient kinds retry, owner kinds stop with a Today banner`() = runTest {
        var next: AiResult<app.kalil.ai.FoodAnalysis> = result(AiFailureKind.QUOTA_TODAY)
        val service = AnalysisService(
            ctx,
            food,
            PhotoStore(ctx, t.dayClock),
            LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock),
            object : app.kalil.ai.AiProvider {
                override suspend fun analyzeFood(request: app.kalil.ai.FoodRequest) = next
            },
            AiRateLimiter(),
            t.db.profileDao(),
            t.dayClock,
            settings = settings(backgroundScope).also { s -> store = s },
        )
        val id = service.startText("toast", MealSlot.BREAKFAST)
        listOf(
            AiFailureKind.TIMEOUT,
            AiFailureKind.NO_NETWORK,
            AiFailureKind.SERVER,
            AiFailureKind.QUOTA_TODAY,
            AiFailureKind.RATE_LIMIT,
        ).forEach {
            next = result(it)
            t.advance(MINUTE_PLUS) // past the app's own per-minute limiter (F05 E1)
            assertThat(service.analyze(id)).isEqualTo(AnalyzeOutcome.Retry)
        }
        assertThat(store.current().aiProblem).isNull()
        listOf(
            AiFailureKind.NOT_IN_FREE_TIER to "NOT_IN_FREE_TIER",
            AiFailureKind.MODEL_NOT_FOUND to "MODEL_NOT_FOUND",
            AiFailureKind.BAD_KEY to "BAD_KEY",
        ).forEach { (kind, banner) ->
            next = result(kind)
            t.advance(MINUTE_PLUS)
            assertThat(service.analyze(id)).isEqualTo(AnalyzeOutcome.Stop) // never retried forever (G8)
            assertThat(store.current().aiProblem).isEqualTo(banner)
        }
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING) // the meal is kept, waiting
    }

    private lateinit var store: app.kalil.data.settings.SettingsStore

    private companion object {
        const val MINUTE_PLUS = 61_000L
    }
}
