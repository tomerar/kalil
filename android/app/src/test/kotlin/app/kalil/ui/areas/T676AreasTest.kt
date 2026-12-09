package app.kalil.ui.areas

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartTopic
import app.kalil.core.target.Mode
import app.kalil.ui.components.WeightDialog
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.GLASS_TAG
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 014 T676 (FR-V23, ux §6–§7, A-14, A-27): the Water area — the glass, his own cups, „עוד“, „ערוך כוסות“, the week
 * against his goal; the Weight area — the hero chart, the road to the goal, „שקילה“ under the frame, ± 0.1 kg.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T676AreasTest {
    private companion object {
        /** The AlertDialog limit (F65): a Robolectric dialog never idles on the xxhdpi phone qualifiers. */
        const val DIALOG = "w320dp-h470dp-mdpi"
    }

    @get:Rule val compose = createComposeRule()

    private val added = mutableListOf<Pair<String, Int>>()
    private val actions = DrinksActions(onAdd = { d, ml, _ -> added.add(d to ml) })

    private fun water(state: app.kalil.ui.today.TodayUiState = TodaySamples.drinks) = compose.setContent {
        KalilTheme { WaterAreaScreen(state, actions) }
    }

    private fun scrollTo(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onNodeWithTag(AREA_LIST_TAG).performScrollToNode(matcher)

    @Test
    fun `F82_G1 FR-V23 Water - the glass says the day against his goal, his cup logs in one tap`() {
        water()
        compose.onNodeWithText("Goal 2.5 L").assertIsDisplayed()
        compose.onNodeWithTag(GLASS_TAG).assertIsDisplayed()
        compose.onNodeWithContentDescription("1,250 / 2,500 ml").assertIsDisplayed()
        val cup = hasContentDescription("Log Water · 250 ml") and hasClickAction()
        scrollTo(cup)
        compose.onNode(cup).assertHeightIsAtLeast(56.dp).performClick()
        assertThat(added).containsExactly("water" to 250)
    }

    @Test
    fun `F82_G1 FR-V23 Water - „עוד“ opens the amount and drink editor, „ערוך כוסות“ opens the cups editor`() {
        water()
        scrollTo(hasText("More"))
        compose.onNode(hasText("More") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNode(hasSetTextAction() and hasText("Amount (ml)")).assertExists()
        scrollTo(hasText("Edit cups"))
        compose.onNodeWithText("Edit cups").performClick()
        scrollTo(hasContentDescription("Edit the cup Water · 250 ml"))
    }

    @Test
    fun `F84_G3 FR-V23 Water - the list, last again and remove last stay as in 1_9_3`() {
        water()
        scrollTo(hasContentDescription("Log again: Water · 750 ml"))
        scrollTo(hasContentDescription("Remove the last drink"))
        scrollTo(hasText("Coffee with milk", substring = true))
    }

    @Test
    fun `F82_G1 FR-V23 Water - the chart's week is his own drinks, against his own goal, ending on the shown day`() {
        val week = weekOf(TodaySamples.drinks)
        assertThat(week.goal).isEqualTo(2500.0)
        assertThat(week.today).isEqualTo(LocalDate.of(2026, 11, 7))
        assertThat(week.days.keys.max()).isEqualTo(LocalDate.of(2026, 11, 7))
        assertThat(week.days.keys.min()).isEqualTo(LocalDate.of(2026, 11, 1))
        assertThat(week.days.getValue(LocalDate.of(2026, 11, 1)).value).isEqualTo(2100.0)
        // On an earlier day the week ends on that day, and „today“ (never averaged) stays the real today.
        val earlier = weekOf(TodaySamples.drinks.copy(day = "2026-11-05", dayOffset = 2))
        assertThat(earlier.days.keys.max()).isEqualTo(LocalDate.of(2026, 11, 5))
        assertThat(earlier.today).isEqualTo(LocalDate.of(2026, 11, 7))
    }

    @Test
    fun `T414c Water on an earlier day says the day the cups log onto`() {
        water(TodaySamples.drinks.copy(day = "2026-11-06", dayOffset = 1))
        scrollTo(hasText("On 2026-11-06", substring = true))
    }

    @Test
    fun `F82 FR-V23 A-27 Weight in LOSS - the road from the first weigh-in to the goal, in percent`() {
        compose.setContent {
            KalilTheme {
                WeightAreaScreen(
                    ProgressSamples.sample.copy(startKg = 94.0, goalShare = 0.2),
                    emptyList(),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    {},
                )
            }
        }
        compose.onNodeWithText("The trend, not one weigh-in").assertIsDisplayed()
        scrollTo(hasText("20% of the way"))
        compose.onNodeWithText("The way to the goal").assertIsDisplayed()
        compose.onNodeWithText("94.0 → 80.0", substring = true).assertIsDisplayed()
    }

    /** T687 F82 B2: no weigh-ins yet → the first-weigh-in place with its pill; no empty chart. */
    @Test
    fun `F82_B2 no weigh-ins yet - the first weigh-in card and its pill, no empty chart`() {
        compose.setContent {
            KalilTheme {
                WeightAreaScreen(app.kalil.ui.progress.ProgressUiState(loading = false), emptyList(), {
                }, {}, {}, { _, _ -> }, {})
            }
        }
        compose.onNodeWithText("No weigh-ins yet").assertIsDisplayed()
        compose.onNodeWithText("Your weight trend shows here after your first weigh-in.").assertIsDisplayed()
        assertThat(
            compose.onAllNodes(hasContentDescription("Open the chart full screen")).fetchSemanticsNodes(),
        ).isEmpty()
        assertThat(
            compose.onAllNodes(hasTestTag(app.kalil.ui.components.PLOT_TAG), true).fetchSemanticsNodes(),
        ).isEmpty()
    }

    /** T687 F82 E3: 4.9 L of water reads right on the glass, inside the screen. */
    @Test
    fun `F82_E3 4_9 L of water - the glass says 4,900 of 2,500 ml, inside the screen`() {
        water(TodaySamples.drinks.copy(waterMl = 4900))
        val glass = compose.onNodeWithContentDescription("4,900 / 2,500 ml")
        glass.assertIsDisplayed()
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val b = glass.fetchSemanticsNode().boundsInRoot
        assertThat(b.left).isAtLeast(root.left)
        assertThat(b.right).isAtMost(root.right)
    }

    @Test
    fun `A-27 Weight while maintaining - no bar, no percent, plain words`() {
        compose.setContent {
            KalilTheme {
                WeightAreaScreen(
                    ProgressSamples.sample.copy(mode = Mode.MAINTENANCE, goalShare = null, startKg = 94.0),
                    emptyList(),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    {},
                )
            }
        }
        scrollTo(hasText("Maintaining weight"))
        assertThat(compose.onAllNodes(hasText("of the way", substring = true)).fetchSemanticsNodes()).isEmpty()
        assertThat(compose.onAllNodes(hasText("At this pace", substring = true)).fetchSemanticsNodes()).isEmpty()
    }

    /** 015 T710 (FR-D22, D-112 amends FR-V23): the projected date sits under „הדרך ליעד“, inside its card. */
    @Test
    fun `F87 FR-D22 Weight in LOSS - the date line under the road`() {
        compose.setContent {
            KalilTheme {
                WeightAreaScreen(
                    ProgressSamples.sample.copy(
                        startKg = 94.0,
                        goalShare = 0.2,
                        today = LocalDate.of(2026, 12, 7),
                        goalDate = app.kalil.core.target.GoalDate.OnDate(
                            LocalDate.of(2027, 3, 14),
                            14.0,
                            false,
                            7.0,
                            0.5,
                        ),
                    ),
                    emptyList(),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    {},
                )
            }
        }
        scrollTo(hasText("around March 14, 2027", substring = true))
        val road = compose.onNodeWithTag(ROAD_TAG).fetchSemanticsNode().boundsInRoot
        val line = compose.onNodeWithText("around March 14, 2027", substring = true).fetchSemanticsNode().boundsInRoot
        assertThat(line.top).isAtLeast(road.top)
        assertThat(line.bottom).isAtMost(road.bottom)
    }

    @Test
    @Config(qualifiers = DIALOG)
    fun `FR-V23 Weight - „שקילה“ is the area's pill, 60 dp, and opens the weigh-in with ± 0_1 kg from the trend`() {
        var saved: Double? = null
        compose.setContent {
            KalilTheme {
                WeightAreaScreen(ProgressSamples.sample, emptyList(), {}, {}, { saved = it }, { _, _ -> }, {})
            }
        }
        compose.onNode(hasText("Weigh in") and hasClickAction()).assertHeightIsAtLeast(60.dp).performClick()
        val trend = ProgressSamples.sample.latestTrendKg!!
        compose.onNodeWithContentDescription("More: 0.1 kg").assertHeightIsAtLeast(48.dp).performClick()
        val up = String.format(java.util.Locale.ROOT, "%.1f", Math.round((trend + 0.1) * 10) / 10.0)
        compose.onNode(hasSetTextAction() and hasText(up)).assertExists()
        compose.onNodeWithContentDescription("Less: 0.1 kg").performClick()
        compose.onNodeWithContentDescription("Less: 0.1 kg").performClick()
        compose.onNode(hasText("Save") and hasClickAction()).performClick()
        assertThat(saved).isEqualTo(Math.round((trend - 0.1) * 10) / 10.0)
    }

    @Test
    @Config(qualifiers = DIALOG)
    fun `F82_G5 P8 the weigh-in - typed first, one character at a time, then ± from the typed value`() {
        var saved: Double? = null
        compose.setContent { KalilTheme { WeightDialog(null, 85.0, onDismiss = {}) { saved = it } } }
        val field = compose.onNode(hasSetTextAction())
        "84.5".forEach { field.performTextInput("$it") }
        compose.onNodeWithContentDescription("More: 0.1 kg").performClick()
        compose.onNode(hasText("Save") and hasClickAction()).performClick()
        assertThat(saved).isEqualTo(84.6)
    }

    @Test
    @Config(qualifiers = DIALOG)
    fun `P8 holding + repeats, and its release adds no extra step`() {
        var saved: Double? = null
        compose.setContent { KalilTheme { WeightDialog(null, 85.0, onDismiss = {}) { saved = it } } }
        compose.onNodeWithContentDescription("More: 0.1 kg").performTouchInput { longClick(durationMillis = 1_000) }
        compose.onNode(hasText("Save") and hasClickAction()).performClick()
        // 500 ms, then a step every 90 ms: 85.0 + 0.6 (six steps by 950 ms), never a seventh on the release.
        assertThat(saved).isWithin(0.001).of(85.6)
    }

    @Test
    @Config(qualifiers = DIALOG)
    fun `F82 I1 a rotation keeps the typed weight`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { WeightDialog(null, 85.0, onDismiss = {}) {} } }
        val field = compose.onNode(hasSetTextAction())
        "83.2".forEach { field.performTextInput("$it") }
        restore.emulateSavedInstanceStateRestore()
        compose.onNode(hasSetTextAction() and hasText("83.2")).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `Hebrew at 200 percent - שתייה with עוד and ערוך כוסות`() {
        water()
        compose.onNodeWithText("שתייה").assertIsDisplayed()
        scrollTo(hasText("עוד"))
        scrollTo(hasText("ערוך כוסות"))
        compose.onNode(hasText("ערוך כוסות")).performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `Hebrew - the Weight area's road and its pill`() {
        compose.setContent {
            KalilTheme {
                WeightAreaScreen(
                    ProgressSamples.sample.copy(startKg = 94.0, goalShare = 0.2),
                    emptyList(),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    {},
                )
            }
        }
        compose.onNodeWithText("שקילה").assertIsDisplayed()
        scrollTo(hasText("הדרך ליעד"))
    }

    @Test
    fun `FR-V23 the Water chart opens the water full view at its range`() {
        val opened = mutableListOf<app.kalil.ui.navigation.ChartFullDest>()
        compose.setContent {
            KalilTheme { WaterAreaScreen(TodaySamples.drinks, actions, onOpenChart = { opened.add(it) }) }
        }
        val open = hasContentDescription("Open the chart full screen", substring = true)
        scrollTo(open)
        compose.onNode(open).performClick()
        assertThat(opened.single().topic).isEqualTo(ChartTopic.WATER.name)
    }
}
