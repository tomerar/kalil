package app.kalil.ui.safety

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.target.SafetyAnswer
import app.kalil.core.target.SafetyOffer
import app.kalil.ui.onboarding.GoalLinks
import app.kalil.ui.onboarding.SetupScreen
import app.kalil.ui.onboarding.SetupUiState
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * 013 T647 (FR-C03, A-12, A-15, A-36; P7): the check's screens — every answer a TalkBack checkbox with its words,
 * every target ≥ 48 dp at 100 % and 200 %, numbers bidi-isolated in Hebrew, the Settings › „היעד שלי“ button in
 * editing mode only, and no code path that could save, log or send an answer.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T647SafetyUiTest {
    @get:Rule val compose = createComposeRule()

    @After fun reset() = RuntimeEnvironment.setFontScale(1f)

    private val state = mutableStateOf(SafetySamples.question)
    private val calls = mutableListOf<String>()

    private fun show(scale: Float = 1f, hebrew: Boolean = false) {
        RuntimeEnvironment.setFontScale(scale)
        if (hebrew) RuntimeEnvironment.setQualifiers("+iw")
        compose.setContent {
            KalilTheme {
                SafetyCheckScreen(
                    state.value,
                    SafetyActions(
                        onToggle = { calls += "toggle" },
                        onNone = { calls += "none" },
                        onNext = { calls += "next" },
                        onAccept = { _, on -> calls += "accept $on" },
                        onApply = { calls += "apply" },
                        onDecline = { calls += "decline" },
                        onUndo = { calls += "undo" },
                        onContinue = { calls += "continue" },
                    ),
                )
            }
        }
        compose.waitForIdle()
    }

    /** Every tappable node (click or toggle) has a touch target of at least 48 × 48 dp. */
    private fun assertTargets(where: String) {
        val min = with(compose.density) { 48.dp.toPx() } - 0.5f
        val tappable = compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick),
            useUnmergedTree = false,
        ).fetchSemanticsNodes()
        assertWithMessage(where).that(tappable).isNotEmpty()
        tappable.forEach { n ->
            // The node's own size (a row half under the fold is clipped in its bounds, not in its size) or its
            // touch target, whichever is larger.
            val r = n.touchBoundsInRoot
            assertWithMessage("$where: ${n.config}").that(maxOf(r.height, n.size.height.toFloat())).isAtLeast(min)
            assertWithMessage("$where: ${n.config}").that(maxOf(r.width, n.size.width.toFloat())).isAtLeast(min)
        }
    }

    /** BUG-113 (R-2): before → after says the manual target is turned off by the pregnancy offer. */
    @Test
    fun `BUG-113 R-2 the pregnancy offer shows the manual target going off in before → after`() {
        val before = app.kalil.core.target.ProfileSnapshot(
            app.kalil.core.target.Mode.LOSS,
            0.5,
            1500,
            140,
            80.0,
            manualTargetKcal = 1400,
        )
        state.value = SafetyUiState(
            stage = SafetyStage.RESULT,
            answers = setOf(SafetyAnswer.PREGNANT),
            offers = listOf(SafetyOffer.ToMaintenance),
            accepted = setOf(SafetyOffer.ToMaintenance),
            before = before,
        )
        show()
        compose.onNodeWithText("Your own target:", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("kcal → off, so there is no deficit", substring = true).assertExists()
    }

    /** BUG-116 (R-14): the calm line after a failed write. */
    @Test
    fun `BUG-116 R-14 a failed write shows the calm line`() {
        state.value = SafetySamples.applied.copy(failed = true)
        show()
        compose.onNodeWithText("Couldn’t save this time — nothing changed. Please try again.").performScrollTo()
            .assertExists()
    }

    @Test
    fun `TalkBack - each answer is a checkbox with its words, none is the default, the title is a heading`() {
        state.value = SafetyUiState()
        show()
        val boxes = compose.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
        ).fetchSemanticsNodes()
        assertThat(boxes).hasSize(SafetyAnswer.entries.size + 1)
        listOf(
            "Pregnant or trying",
            "Breastfeeding",
            "An eating disorder, now or in the past",
            "Insulin or a medicine that can cause low sugar",
            "Kidney disease",
            "None of these",
        ).forEach {
            compose.onNode(
                hasText(it) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState),
            ).assertExists()
        }
        compose.onNode(
            hasText("None of these") and SemanticsMatcher.expectValue(
                SemanticsProperties.ToggleableState,
                androidx.compose.ui.state.ToggleableState.On,
            ),
        ).assertExists()
        compose.onNode(
            hasText("A quick check before we go on") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),
        )
            .assertExists()
        compose.onNodeWithText("Your answers aren’t saved anywhere.").assertExists() // DS-22
        compose.onNodeWithText("Kidney disease").performClick()
        compose.onNodeWithText("None of these").performClick()
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        assertThat(calls).containsExactly("toggle", "none", "next").inOrder()
    }

    @Test
    fun `the offers - unticked by default, before → after only for what is ticked, Continue and Not now`() {
        state.value = SafetySamples.result.copy(accepted = emptySet())
        show()
        compose.onNode(
            hasText("Change protein target to 75 g") and SemanticsMatcher.expectValue(
                SemanticsProperties.ToggleableState,
                androidx.compose.ui.state.ToggleableState.Off,
            ),
        ).performScrollTo().assertExists()
        compose.onAllNodes(hasText("→", substring = true)).fetchSemanticsNodes().let { assertThat(it).isEmpty() }
        state.value = SafetySamples.result
        compose.waitForIdle()
        val pace = compose.onNode(hasText("Pace:", substring = true)).fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString { it.text }
        assertThat(pace).contains("0.75\u2069\u00A0→\u00A0\u20680.5") // DS-13: one unbreakable run
        compose.onNodeWithText("Protein: 140\u00A0→\u00A075 g").performScrollTo().assertExists() // DS-13
        compose.onNodeWithText("Daily calorie minimum: 1,500\u00A0→\u00A01,800 kcal").assertExists() // DS-13
        compose.onNodeWithText("Not now").performScrollTo().performClick()
        assertThat(calls).containsExactly("decline")
    }

    @Test
    fun `48 dp - every tap target on every screen at 200 percent`() {
        show(scale = 2f)
        listOf(SafetySamples.question, SafetySamples.result, SafetySamples.applied, SafetySamples.backToLoss).forEach {
            state.value = it
            compose.waitForIdle()
            assertTargets("${it.stage} 200 %")
        }
    }

    @Test
    fun `48 dp at 100 percent and the saved screen - „בטל“ and Continue`() {
        state.value = SafetySamples.applied
        show()
        assertTargets("applied")
        compose.onNode(
            // DS-13: the title says what changed.
            hasText("Target updated ✓") and SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion),
        ).assertExists()
        compose.onNodeWithText("Undo").performClick()
        compose.onNodeWithText("Continue").performClick()
        assertThat(calls).containsExactly("undo", "continue").inOrder()
    }

    @Test
    fun `RTL - Hebrew words, numbers isolated so before → after reads the right way`() {
        state.value = SafetySamples.result
        show(hebrew = true)
        compose.onNodeWithText("האם משהו מאלה נכון לגביך/ייך?", substring = true).assertDoesNotExist() // RESULT (DS-6)
        compose.onNodeWithText("מחלת כליות").performScrollTo().assertExists()
        val pace = compose.onNode(hasText("קצב:", substring = true)).fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString { it.text }
        assertThat(pace).contains("⁨0.75⁩\u00A0←\u00A0⁨0.5⁩") // DS-13
        compose.onNodeWithText("לא עכשיו").performScrollTo().assertExists()
    }

    @Test
    fun `the home card - its words, a ✕ that TalkBack names, both 48 dp`() {
        compose.setContent { KalilTheme { SafetyCard(onOpen = { calls += "open" }, onDismiss = { calls += "x" }) } }
        compose.onNodeWithText("A 30-second safety check for your target").performClick() // DS-7
        compose.onNodeWithTag(SAFETY_CARD_START_TAG).assertTextEquals("Start").performClick() // DS-7: a way in
        compose.onNode(hasContentDescription("Dismiss")).performClick()
        assertThat(calls).containsExactly("open", "open", "x").inOrder()
        assertTargets("card")
    }

    @Test
    fun `A-15 Settings › My goal - „Safety check“ under the target preview in editing mode only`() {
        val goal = mutableStateOf(
            SetupUiState(
                step = 1,
                birthYear = "1988",
                heightCm = "178",
                weightKg = "92",
                goalWeightKg = "80",
                maxPace = 0.92,
                preview = app.kalil.core.target.TargetResult(1848, 2540, 550, 1990, app.kalil.core.target.Limit.PACE),
            ),
        )
        compose.setContent {
            KalilTheme { SetupScreen(goal.value, GoalLinks(onSafetyCheck = { calls += "safety" })) {} }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Safety check").assertDoesNotExist() // onboarding: the check is its own step
        goal.value = goal.value.copy(editing = true)
        compose.waitForIdle()
        compose.onNodeWithText("Safety check").performScrollTo().performClick()
        assertThat(calls).containsExactly("safety")
        compose.onNodeWithText("How is this calculated?").assertDoesNotExist() // T648 wires it
    }

    @Test
    fun `F75_E3 SC-C4 A-12 no code path can save, log or send an answer`() {
        val root = File("src/main/kotlin/app/kalil")
        val check =
            listOf(
                File(root, "ui/safety/SafetyCheckScreen.kt"),
                File(root, "ui/safety/SafetyCheckViewModel.kt"),
                File(root, "target/SafetyApplier.kt"),
            )
        check.forEach { f ->
            // Code only: the KDoc may say what is never done.
            val text = f.readLines().map { it.substringBefore("//").trim() }.filterNot {
                it.startsWith("*") ||
                    it.startsWith("/*")
            }
                .joinToString("\n")
            listOf(
                "rememberSaveable",
                "SavedStateHandle",
                "savedStateHandle",
                "KLog",
                "Log.",
                "println",
                "putExtra",
                "SettingsStore",
                "ChangeWriter",
            ).forEach {
                assertWithMessage("${f.name} uses $it").that(text).doesNotContain(it)
            }
        }
        // Nothing that leaves the phone or outlives the screen reads the check.
        val elsewhere = root.walkTopDown().filter { it.extension == "kt" }
            .filterNot { it.invariantSeparatorsPath.contains("/ui/safety/") || it.name == "SafetyApplier.kt" }
            .filter { f ->
                listOf("backup", "sync", "coach", "diagnostics", "widget", "data", "claude", "notify")
                    .any { f.invariantSeparatorsPath.contains("/kalil/$it/") }
            }
            .toList()
        assertThat(elsewhere.size).isAtLeast(20)
        elsewhere.forEach { f ->
            val text = f.readText()
            listOf("SafetyAnswer", "SafetyUiState", "SafetyCheckViewModel", "SafetyOffer").forEach {
                assertWithMessage("${f.path} reads $it").that(text).doesNotContain(it)
            }
        }
        // The routes carry no argument (no answer in a back stack entry).
        val routes = File(root, "ui/navigation/Routes.kt").readText()
        assertThat(routes).contains("@Serializable data object OnboardingSafetyRoute")
        assertThat(routes).contains("@Serializable data object SafetyCheckDest")
        assertThat(SafetyOffer.Protein(75).toString()).doesNotContain("KIDNEY")
    }
}
