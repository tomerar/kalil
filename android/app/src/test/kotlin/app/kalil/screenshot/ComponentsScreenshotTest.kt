package app.kalil.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.CaptureAction
import app.kalil.ui.components.CaptureFab
import app.kalil.ui.components.ClaudeCard
import app.kalil.ui.components.ClaudeCardBody
import app.kalil.ui.components.DiffRow
import app.kalil.ui.components.EmptyState
import app.kalil.ui.components.EntryBadge
import app.kalil.ui.components.EntryRow
import app.kalil.ui.components.FastingTimer
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.KalilRing
import app.kalil.ui.components.MealSlotSection
import app.kalil.ui.components.MealSlotState
import app.kalil.ui.components.MetricTile
import app.kalil.ui.components.NextActionCard
import app.kalil.ui.components.ProgressRow
import app.kalil.ui.components.ProposalCard
import app.kalil.ui.theme.KalilTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Component library galleries (T099) across the full matrix. Sample texts are English test
 * data on purpose: the matrix checks layout/RTL/scale; translated labels come from resources.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ComponentsScreenshotTest {
    @Test
    fun ringsAndTiles() = captureMatrix("components_rings") {
        Gallery {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // 008 FR-E61: the consistency chip replaced the logging streak chip here.
                app.kalil.ui.today.ConsistencyChip(app.kalil.core.day.WeekCount(3, 3, lastWeek = false), {})
            }
            // 014 T666 (FR-V20, A-3): the ring cluster replaced the three small rings — calories + protein.
            app.kalil.ui.components.RingCluster(
                app.kalil.ui.components.CalorieRingUi(0.58f, 820, "kcal left", "820 kcal left"),
                listOf(
                    app.kalil.ui.components.MacroRingUi(
                        "Protein",
                        85,
                        140,
                        "85/140 g",
                        "Protein 85 of 140 grams",
                        KalilTheme.data.protein,
                        KalilTheme.area.water.track,
                    ),
                ),
            )
            app.kalil.ui.components.RingCluster(
                app.kalil.ui.components.CalorieRingUi(1.06f, 120, "kcal over the target", "120 over"),
                emptyList(),
            )
            KalilRing(0.58f, "820", "kcal", "1,130 / 1,950", "820 kcal left")
            KalilRing(1.08f, "+150", "kcal", "2,100 / 1,950", "150 over", size = 140.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    Icons.Rounded.WaterDrop,
                    "Water",
                    "1,250 ml",
                    KalilTheme.data.water,
                    goal = "2,500 ml",
                    actionLabel = "+250",
                    onAction = {},
                )
                MetricTile(Icons.Rounded.MonitorWeight, "Weight", "92.4 kg", KalilTheme.data.weightTrend, onClick = {})
            }
        }
    }

    /**
     * 014 T667 (FR-V20, V23): the area tiles in their container colours with one action each — water's filled „+N“
     * over the wave, a weight tile with its 7-day line, a tile with words only, a wide tile — and an area hero.
     */
    @Test
    fun `T667 area tiles and the area hero`() = captureMatrix("components_tiles") {
        Gallery {
            val area = KalilTheme.area
            app.kalil.ui.components.AreaTileGrid(
                2,
                listOf(
                    { m ->
                        app.kalil.ui.components.AreaTile(
                            area.water,
                            "Water",
                            "1.3 of 2.5 L",
                            {},
                            app.kalil.ui.components.AreaPill(app.kalil.ui.components.ltr("+330"), {}),
                            m,
                            value = "1.3",
                            caption = "L of 2.5",
                            filledAction = true,
                            backdrop = {
                                app.kalil.ui.components.WaterWave(
                                    0.52f,
                                    area.water.accent.copy(alpha = 0.22f),
                                    Modifier.matchParentSize(),
                                )
                            },
                        )
                    },
                    { m ->
                        app.kalil.ui.components.AreaTile(
                            area.movement,
                            "Movement",
                            "6,240 of 8,000",
                            {},
                            app.kalil.ui.components.AreaPill("+ Workout", {}),
                            m,
                            value = "6,240",
                            caption = "of 8,000",
                        )
                    },
                    { m ->
                        app.kalil.ui.components.AreaTile(
                            area.weight,
                            "Weight",
                            "Trend 92.6",
                            {},
                            app.kalil.ui.components.AreaPill("Weigh in", {}),
                            m,
                            caption = "Trend 92.6",
                            graphic = {
                                app.kalil.ui.components.TileSparkline(
                                    listOf(93.4, 93.1, null, 92.9, 92.8, 92.7, 92.6),
                                    area.weight.accent,
                                )
                            },
                        )
                    },
                    { m ->
                        app.kalil.ui.components.AreaTile(
                            area.fasting,
                            "Fasting",
                            "Until 20:00 · Eating window open",
                            {},
                            app.kalil.ui.components.AreaPill("Start", {}),
                            m,
                            value = "Until 20:00",
                            caption = "Eating window open",
                        )
                    },
                    { m ->
                        app.kalil.ui.components.AreaTile(
                            area.weight,
                            "Weight",
                            "Not weighed in today",
                            {},
                            null,
                            m,
                            caption = "Not weighed in today",
                        )
                    },
                ),
            )
            app.kalil.ui.components.AreaHero(area.water) {
                Text("1.3", style = KalilTheme.type.display)
                Text("L of 2.5")
            }
        }
    }

    /** 008 T552 (FR-E61, FR-E62): the chip both ways and the 8-week bars — one neutral colour, numbers, no red. */
    @Test
    fun `F44_G2 consistency chip and bars`() = captureMatrix("components_consistency") {
        Gallery {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                app.kalil.ui.today.ConsistencyChip(app.kalil.core.day.WeekCount(3, 3, lastWeek = false), {})
                app.kalil.ui.today.ConsistencyChip(app.kalil.core.day.WeekCount(6, 7, lastWeek = true), {})
            }
            app.kalil.ui.components.ConsistencyBars(app.kalil.ui.today.TodaySamples.lunchtime.consistency.bars)
        }
    }

    @Test
    fun cards() = captureMatrix("components_cards") {
        Gallery {
            NextActionCard("Snap your lunch — window closes at 14:00", "Snap", {})
            MealSlotSection("Lunch", "12:30–14:00", 640, MealSlotState.LOGGED) {
                EntryRow("Shakshuka + 2 slices bread", 520, 24, 48, 26, badge = EntryBadge.AI, onDelete = {})
                EntryRow("Coffee with milk", 120, 6, 10, 6, badge = EntryBadge.PENDING)
            }
            MealSlotSection("Snack", "16:30–17:30", null, MealSlotState.MISSED)
            MealSlotSection("Dinner", "19:00–20:30", null, MealSlotState.UPCOMING)
            ProposalCard(
                "Lunch correction",
                listOf(
                    DiffRow("Lunch", "640", "760"),
                ),
                "Rice looks fried — added ~1 tbsp oil.",
                {
                },
                {},
                {},
            )
        }
    }

    @Test
    fun claudeAndFasting() = captureMatrix("components_claude") {
        Gallery {
            ClaudeCard(
                "Daily summary",
                "Great protein day. Tomorrow: water before lunch.",
                "23:00",
                card = ClaudeCardBody.Progress(listOf(ProgressRow("Calories", 1820f, 1950f, "1,820 / 1,950"))),
                quickReplies = listOf("Thanks"),
            )
            ClaudeCard(
                "Plan",
                "Two small steps.",
                "14:02",
                card = ClaudeCardBody.Checklist(listOf("Glass of water" to true, "10 squats" to false)),
            )
            FastingTimer(0.83f, "Fasting", "13:20", "16:00", "20:00", "12:00", size = 180.dp) {
                Button(onClick = {}) { Text("End fast") }
            }
        }
    }

    @Test
    fun captureFabExpanded() = captureMatrix("components_fab") {
        Column(Modifier.padding(16.dp)) {
            EmptyState("Your day starts here", "Snap your first meal.", Modifier.weight(1f))
            CaptureFab(
                expanded = true,
                onExpandedChange = {},
                onCamera = {},
                actions = listOf(
                    CaptureAction(Icons.Rounded.Star, "Favorite") {
                    },
                    CaptureAction(Icons.Rounded.WaterDrop, "Water") {},
                ),
                modifier = Modifier.align(androidx.compose.ui.Alignment.End),
            )
        }
    }

    /** 013 T643 (FR-B04, design-system §Q): the three sizes and every kind, on the theme surface, light and dark. */
    @Test
    fun `T643 bubble sizes and kinds`() = captureMatrix("components_bubble") {
        Gallery {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                KalilBubble(BubbleKind.WATER, BubbleSize.SMALL)
                KalilBubble(BubbleKind.CLOSED, BubbleSize.MEDIUM)
                KalilBubble(BubbleKind.WELCOME, BubbleSize.LARGE)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BubbleKind.entries.forEach { KalilBubble(it, BubbleSize.MEDIUM) }
            }
        }
    }

    /** 013 T643 / A-35: an empty state with its optional LARGE bubble above the title. */
    @Test
    fun `T643 empty state with a bubble`() = captureMatrix("components_empty_bubble") {
        // DS-24: from the string resources, so the Hebrew goldens show Hebrew.
        EmptyState(
            androidx.compose.ui.res.stringResource(app.kalil.R.string.progress_empty_title),
            androidx.compose.ui.res.stringResource(app.kalil.R.string.weight_empty_body),
            actionLabel = androidx.compose.ui.res.stringResource(app.kalil.R.string.area_quick_weigh),
            onAction = {},
            bubble = BubbleKind.WEIGHT,
        )
    }
}

@Composable
private fun Gallery(content: @Composable () -> Unit) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { content() }
}
