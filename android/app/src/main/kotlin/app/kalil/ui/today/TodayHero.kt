package app.kalil.ui.today

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.habits.FastState
import app.kalil.core.layout.Hero
import app.kalil.ui.components.CalorieRingUi
import app.kalil.ui.components.MacroRingUi
import app.kalil.ui.components.RingCluster
import app.kalil.ui.components.STACK_FONT_SCALE
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

/** 014 T666 (A-2): what the hero's Food part does; null = that action is hidden (a planned day, A-15). */
class HeroFood(
    val onOpenFood: () -> Unit = {},
    val onAddFood: (() -> Unit)? = null,
    /** D-94 (T612a): on a closed day the action reads „היום סגור ✓ · פתח מחדש“ and reopens it (one tap). */
    val onReopenFood: (() -> Unit)? = null,
)

/**
 * 014 T666 (FR-V20, A-2, A-3, A-4): Today's `hero` item.
 * - The top row: the week chip (D-73, under its 1.9.3 conditions) and the 48 dp „מה הטבעות אומרות“ that opens the
 *   rings' legend in one tap — in every hero variant, so neither tap count changes; the one-time hint under it.
 * - One hero height for every variant ([HERO_MIN_HEIGHT]): the anchors below never move when a fast starts (F15 G2).
 * - RING: the [RingCluster] in a card, with the medication line and chips and Today's Food part inside it.
 *   FASTING (`FastingSplitHero` / `FastingCard`) and CALM: the Food part is its own card directly under the hero.
 * - „איך זה מחושב?“ under the card (none while targets rest, CALM).
 */
@Composable
internal fun HeroSection(
    hero: Hero,
    state: TodayUiState,
    onOpenTarget: () -> Unit,
    fast: FastActions,
    onPending: (() -> Unit)?,
    calmBubble: app.kalil.ui.components.BubbleKind?,
    food: HeroFood,
    onRingsHintSeen: () -> Unit,
    onHowCalculated: (() -> Unit)?,
) {
    var legend by rememberSaveable { mutableStateOf(false) } // F1-36a
    val openLegend = {
        legend = true
        if (state.ringsHint) onRingsHintSeen() // T478 (A-6): a tap on the control or on the hint sets it
    }
    // The fasting hero falls back to the rings when the fast ended while Today was open (never an empty box).
    val ringCard = hero == Hero.RING ||
        (hero == Hero.FASTING && state.fasting !is FastState.Fasting && state.fasting !is FastState.KitchenClosed)
    // 014 T672 (FR-V20, ux §1): the rings in the brightest card; the fasting hero in the fasting container (its
    // own area's colours, FR-V01); CALM as it was. The Food part is the ring card's footer, else its own card
    // under the hero.
    val fastingCard = hero == Hero.FASTING && !ringCard
    val large = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    val area = KalilTheme.area.fasting
    val heroModifier = when {
        ringCard -> Modifier.padding(horizontal = 16.dp).background(heroCardColor(), CardShape)
        fastingCard -> Modifier.padding(horizontal = 16.dp).background(area.container, CardShape)
        else -> Modifier
    }
    Column(Modifier.fillMaxWidth()) {
        Column(heroModifier) {
            HeroTopRow(state, openLegend)
            // T478 (A-6, P1): one time, after the first-Today tour — the rings have words behind a tap. It takes its
            // height from the hero's own room (the rings need less than the fasting hero), so nothing below moves.
            if (state.ringsHint) RingsHint(openLegend, Modifier.align(Alignment.End))
            // At large text every variant grows anyway (the fasting hero most): no reserved room there, so the rings
            // hero stays short and the tiles stay reachable (P5).
            val room = when {
                large -> 0.dp
                state.ringsHint -> HERO_MIN_HEIGHT - HINT_HEIGHT
                else -> HERO_MIN_HEIGHT
            }
            Box(Modifier.fillMaxWidth().heightIn(min = room), contentAlignment = Alignment.Center) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides
                        if (fastingCard) area.onContainer else androidx.compose.material3.LocalContentColor.current,
                ) {
                    HeroContent(hero, ringCard, state, onOpenTarget, fast, onPending, calmBubble)
                }
            }
            // 009 FR-RX20/RX21: inside the card under the rings, outside their click (each chip its own TalkBack stop).
            LocalMedHero.current?.let { h ->
                val inset = Modifier.padding(horizontal = 16.dp)
                if (h.firstMeal) {
                    Text(
                        stringResource(
                            R.string.med_protein_first,
                            ltr("${formatNumber(state.proteinG)} / ${formatNumber(state.proteinTargetG)}"),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = inset.padding(top = 8.dp),
                    )
                }
                h.gap?.let { ProteinGapChips(it, h.onChip, inset.padding(top = 8.dp)) }
            }
            if (ringCard) HeroFoodPart(state, food, framed = false)
        }
        if (!ringCard) {
            // P16: the calm hero's bubble stays 48 dp from the Food part's number at large text too (T645 row 11).
            if (large && hero == Hero.CALM) Spacer(Modifier.height(CALM_FOOD_GAP))
            // A-2: in FASTING and CALM the Food part is its own card directly under the hero (no gap: the anchors
            // below stay where the rings hero has them, F15 G2).
            HeroFoodPart(state, food, framed = true)
        }
        // 013 FR-I02: under the card, outside the ring's click; none while targets rest (CALM).
        if (onHowCalculated != null && hero != Hero.CALM) {
            app.kalil.ui.components.CalcLink(onHowCalculated, Modifier.align(Alignment.CenterHorizontally))
        }
    }
    if (legend) RingsLegend(state, onDismiss = { legend = false })
}

/** design-system §R: the hero card is the brightest surface — white on cream in light, a raised tone in dark. */
@Composable
private fun heroCardColor(): Color = app.kalil.ui.components.raisedSurface()

/** A-4: the week chip (start) and the 48 dp „מה הטבעות אומרות“ (end) — the same row in every hero variant. */
@Composable
private fun HeroTopRow(state: TodayUiState, onOpenLegend: () -> Unit) {
    val control: @Composable () -> Unit = {
        Box(
            Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(
                    onClickLabel = stringResource(R.string.rings_legend_open),
                    role = Role.Button,
                    onClick = onOpenLegend,
                )
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.hero_rings_explain),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val inset = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        // Large text: the control wraps under the chip when both do not fit — whole, never a word per line.
        FlowRow(
            inset,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            WeekChip(state)
            Spacer(Modifier.weight(1f))
            control()
        }
    } else {
        Row(inset, verticalAlignment = Alignment.CenterVertically) {
            WeekChip(state)
            Spacer(Modifier.weight(1f))
            control()
        }
    }
}

@Composable
private fun RingsHint(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(
            min = HINT_HEIGHT,
        ).clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.rings_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 008 FR-E61: consistency, not a streak — today only, none in Sick/Break, none with nothing to count. */
@Composable
private fun WeekChip(state: TodayUiState) {
    val paused = !app.kalil.core.lifemode.LifeModeRules.effects(state.lifeMode).showTargets
    // BUG-032: the open state lives outside the chip's condition, so it survives a process death.
    var consistencySheet by rememberSaveable { mutableStateOf(false) }
    val week = state.consistency.week
    if (week != null && state.dayOffset == 0 && !paused) {
        ConsistencyChip(week, { consistencySheet = true })
        if (consistencySheet) ConsistencySheet(state.consistency.bars) { consistencySheet = false }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroContent(
    hero: Hero,
    ringCard: Boolean,
    state: TodayUiState,
    onOpenTarget: () -> Unit,
    fast: FastActions,
    onPending: (() -> Unit)?,
    calmBubble: app.kalil.ui.components.BubbleKind?,
) {
    // Hidden delight #1 (002 T237): long-press the ring → a mini timeline of the day (TalkBack: long-press action).
    var timeline by rememberSaveable { mutableStateOf(false) } // F1-36a
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    if (timeline) DayTimelineSheet(state, onDismiss = { timeline = false })
    when {
        // 014 T672 (D-110, A-15): ring → the Calories full view at „איך נקבע היעד“ (shared element, US-D5 #1).
        ringCard -> Box(
            Modifier.kalilShared(app.kalil.ui.navigation.SharedKeys.RING)
                .combinedClickable(
                    onClickLabel = stringResource(R.string.full_how_target),
                    onClick = onOpenTarget,
                    onLongClickLabel = stringResource(R.string.timeline_title),
                    onLongClick = {
                        haptics.perform(app.kalil.ui.haptics.KalilHaptic.LONG_PRESS) // DR-29
                        timeline = true
                    },
                    hapticFeedbackEnabled = false,
                ),
        ) {
            Column {
                CaloriesCluster(state, onPending)
                // Eating window / cut-off open: the fasting card stays under the rings (review: was lost).
                // (Only these states: a fast starting while Today is visible must not push the anchors — F15 M1.)
                if (state.fasting is FastState.Eating || state.fasting is FastState.Open) {
                    FastingCard(
                        state.fasting,
                        state.fastLiftedToday,
                        Modifier.padding(16.dp),
                        fast.takeIf { state.dayOffset == 0 },
                    )
                }
            }
        }
        // DR-33: the split hero — the fasting timer (start side) and the kcal ring (end side).
        hero == Hero.FASTING -> when (val fasting = state.fasting) {
            is FastState.Fasting -> FastingSplitHero(
                fasting,
                state.fastTimes,
                state.fastStreak,
                state.fastHistory,
                fast.takeIf { state.dayOffset == 0 },
            ) { CompactRing(state) }
            else -> FastingCard(
                state.fasting,
                state.fastLiftedToday,
                Modifier,
                fast.takeIf { state.dayOffset == 0 },
                // 014 T672: drawn on the hero's fasting container, never a card in a card.
                color = Color.Transparent,
            )
        }
        else -> app.kalil.ui.components.SpotlightTile(
            icon = Icons.Rounded.SelfImprovement,
            title = stringResource(R.string.calm_title),
            body = stringResource(R.string.calm_body),
            accent = MaterialTheme.colorScheme.onSecondaryContainer, // neutral, never a data color (FR-D09)
            actionLabel = null,
            onAction = {},
            modifier = Modifier.padding(horizontal = 16.dp),
            bubble = calmBubble,
        )
    }
}

/** FR-V20, A-3: the calorie ring and — only with a stored protein target — the protein ring. */
@Composable
private fun CaloriesCluster(state: TodayUiState, onPending: (() -> Unit)?) {
    val e = state.energy
    val over = e.overKcal > 0
    val caption = stringResource(
        when {
            state.dayOffset != 0 -> leftCaption(state, over) // FT2-09 / FT3-04: planned / that day
            over -> R.string.hero_over
            else -> R.string.hero_left
        },
    )
    val cd = if (over) {
        stringResource(R.string.today_ring_cd_over, formatNumber(e.overKcal), formatNumber(e.targetKcal))
    } else {
        stringResource(ringCd(state), formatNumber(e.remainingKcal), formatNumber(e.targetKcal)) // FT2-09, FT3-04
    }
    val macros = if (state.proteinTargetG > 0) {
        listOf(
            MacroRingUi(
                name = stringResource(R.string.manual_protein),
                grams = state.proteinG,
                target = state.proteinTargetG,
                amount = stringResource(R.string.macro_amount, state.proteinG, state.proteinTargetG),
                contentDescription = stringResource(R.string.hero_protein_a11y, state.proteinG, state.proteinTargetG),
                color = KalilTheme.data.protein,
                // The neutral track every non-food area shares (#EEE8DA light).
                track = KalilTheme.area.water.track,
            ),
        )
    } else {
        emptyList()
    }
    RingCluster(
        CalorieRingUi(e.progress, if (over) e.overKcal else e.remainingKcal, caption, cd),
        macros,
        Modifier.padding(horizontal = 16.dp),
    ) { PendingPhotosLine(state.pendingPhotos, onPending) }
}

/**
 * A-2 (FR-V20): Today's Food part — „אכלת 1,130 מתוך 1,950“ (in Sick/Break „אכלת 1,130“, no target), the per-meal
 * line, and „+ הוסף“ (or „היום סגור ✓ · פתח מחדש“). A tap anywhere else opens Food: TalkBack reads it as the 1.9.3
 * Food card („Food, Breakfast 520. Opens Food“, the SC-H3 selector); the action is a second node.
 * [framed]: its own card (FASTING, CALM); inside the ring card it is the card's footer.
 */
@Composable
internal fun HeroFoodPart(state: TodayUiState, food: HeroFood, framed: Boolean, modifier: Modifier = Modifier) {
    val summary = foodSummary(state)
    val title = stringResource(R.string.area_food)
    val spoken = stringResource(R.string.a11y_area_card, title, summary)
    val showTargets = app.kalil.core.lifemode.LifeModeRules.effects(state.lifeMode).showTargets
    val e = state.energy
    val eaten = if (showTargets) {
        stringResource(R.string.hero_eaten, ltr(formatNumber(e.eatenKcal)), ltr(formatNumber(e.targetKcal)))
    } else {
        stringResource(R.string.hero_eaten_only, ltr(formatNumber(e.eatenKcal)))
    }
    val roles = KalilTheme.area.food
    val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Surface(
        onClick = food.onOpenFood,
        shape = CardShape,
        color = if (framed) heroCardColor() else Color.Transparent,
        // T692 (A-2): the walk's step 1 points here, in every hero variant.
        modifier = modifier.fillMaxWidth().padding(horizontal = if (framed) 16.dp else 0.dp)
            .then(walkAnchor(WalkAnchor.FOOD_PART)),
    ) {
        val body: @Composable (Modifier) -> Unit = { m ->
            Column(
                m.clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                    onClick {
                        food.onOpenFood()
                        true
                    }
                },
            ) {
                Text(eaten, style = MaterialTheme.typography.titleMedium)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val action: @Composable () -> Unit = {
            val reopen = food.onReopenFood?.takeIf { state.dayComplete }
            val (label, cd, onClick) = when {
                reopen != null ->
                    Triple(stringResource(R.string.day_locked_pill), stringResource(R.string.day_locked_cd), reopen)
                food.onAddFood != null -> Triple(
                    stringResource(R.string.area_quick_add),
                    stringResource(R.string.area_quick_add_cd),
                    food.onAddFood,
                )
                else -> Triple(null, null, null)
            }
            if (label != null && onClick != null) {
                FilledTonalButton(
                    onClick = onClick,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = roles.container,
                        contentColor = roles.text,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd.orEmpty() },
                ) { Text(label, maxLines = if (stacked) Int.MAX_VALUE else 1) }
            }
        }
        val padding = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        if (stacked) {
            // P5-02 (BUG-080): at 200 % the action goes under the words, at the end — the words keep the width.
            Column(padding, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                body(Modifier.fillMaxWidth())
                action()
            }
        } else {
            Row(
                padding,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                body(Modifier.weight(1f))
                action()
            }
        }
    }
}

/** A-4: the rings legend for the cluster: the calorie ring, the over-lap, protein against its target. */
@Composable
private fun RingsLegend(state: TodayUiState, onDismiss: () -> Unit) {
    val e = state.energy
    val pct = { part: Int, whole: Int -> if (whole > 0) part * PERCENT / whole else 0 }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rings_legend_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val food = KalilTheme.area.food.accent
                LegendRow(food, stringResource(R.string.rings_legend_calories, pct(e.eatenKcal, e.targetKcal)))
                LegendRow(
                    food.copy(alpha = app.kalil.ui.components.OVER_LAP_ALPHA),
                    stringResource(R.string.rings_legend_over),
                )
                if (state.proteinTargetG > 0) {
                    LegendRow(
                        KalilTheme.data.protein,
                        stringResource(R.string.rings_legend_protein, pct(state.proteinG, state.proteinTargetG)),
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.rings_legend_close))
            }
        },
    )
}

@Composable
private fun LegendRow(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(12.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * One hero height for every variant (under the top row): the anchors below never move between states (US-D3 #2,
 * F15 G2). The fasting split hero is the tallest (≈ 242 dp at 100 %); the rings take 150.
 */
private val HERO_MIN_HEIGHT = 244.dp
private val CALM_FOOD_GAP = 24.dp
private val HINT_HEIGHT = 48.dp
private const val PERCENT = 100
