package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.journal.AreaSummaries
import app.kalil.core.model.MealSlot
import app.kalil.ui.components.AreaPill
import app.kalil.ui.components.AreaTile
import app.kalil.ui.components.AreaTileGrid
import app.kalil.ui.components.TileSparkline
import app.kalil.ui.components.WaterWave
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.navigation.SharedKeys
import app.kalil.ui.theme.KalilTheme
import java.util.Locale
import kotlin.math.abs

/**
 * 011 T611 (FR-H03, A-14): a meal is due. With his usual for it: „כרגיל: <name> · <kcal>“ (one tap logs it) and
 * „משהו אחר“ (→ Add food for that meal). Without one: „רשום <ארוחה>“ → Add food, and „צלם ב-Claude“ as a small extra
 * only when Claude is installed (K-11: no dead end on a phone without it).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealDueCard(
    text: String,
    slot: MealSlot?,
    usual: UsualChip?,
    onUsual: (UsualChip) -> Unit,
    onAddFood: (MealSlot?) -> Unit,
    onSnap: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // 014 T672 (FR-V20, ux §1): the next step is ink (dark: mint), its words 20/700; „צלם“ filled with mint, „כרגיל“
    // with a 2 dp outline, the rest in the card's words colour. Same buttons, same order, same tap counts.
    app.kalil.ui.components.NextStepSurface(modifier.testTag(NEXT_STEP_TAG)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, style = KalilTheme.type.cardTitle)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (usual != null) {
                    val kcal = ltr(formatNumber(usual.kcal))
                    val cd = stringResource(R.string.next_usual_cd, usual.name, kcal)
                    OutlinedButton(
                        onClick = { onUsual(usual) },
                        border = app.kalil.ui.components.nextStepOutline(),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
                    ) {
                        Text(
                            stringResource(R.string.next_usual, app.kalil.ui.components.isolate(usual.name), kcal),
                            maxLines = 2,
                        )
                    }
                    TextButton(
                        onClick = { onAddFood(slot) },
                        colors = app.kalil.ui.components.nextStepTextColors(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.next_other))
                    }
                } else {
                    OutlinedButton(
                        onClick = { onAddFood(slot) },
                        border = app.kalil.ui.components.nextStepOutline(),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            slot?.let { stringResource(R.string.next_log_meal, stringResource(slotName(it))) }
                                ?: stringResource(R.string.area_quick_add_cd),
                        )
                    }
                }
                onSnap?.let { snap ->
                    Button(
                        onClick = snap,
                        colors = app.kalil.ui.components.nextStepButtonColors(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, null, Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.action_snap))
                    }
                }
            }
        }
    }
}

/**
 * What home's area tiles do; null = that tile's action is hidden (another day or a planned day, A-21, ux §2.3). The
 * Food card is the hero's Food part since 014 T666 (A-2): see [HeroFood].
 */
class HomeAreaActions(
    val onOpenWater: () -> Unit = {},
    val onAddDrink: ((String, Int, String) -> Unit)? = null,
    val onOpenWeight: () -> Unit = {},
    val onWeigh: (() -> Unit)? = null,
    val onOpenMovement: () -> Unit = {},
    val onWorkout: (() -> Unit)? = null,
    /** 014 T667: the fasting tile opens the fast's place (Settings › My day until T691's `FastingDest`). */
    val onOpenFasting: () -> Unit = {},
    /** A-17: „התחל“ / „סיים“ on the fasting tile; null = no action (A-21: another day). */
    val fast: FastActions? = null,
)

/**
 * 014 T667 (FR-V20, ux §1): home's area tiles — Water · Movement, then Weight · Fasting (the fasting tile only while a
 * fasting plan is on; without it Weight spans the row). [columns] = `TodayLayout.columns` (A-20). Each tile keeps one
 * quick action on today (D-86, A-21) and the 1.9.3 card's TalkBack sentence (the SC-H3 selectors).
 */
@Composable
internal fun HomeAreaCards(
    state: TodayUiState,
    movement: app.kalil.ui.movement.MovementUi,
    actions: HomeAreaActions,
    modifier: Modifier = Modifier,
    columns: Int = 2,
) {
    val area = KalilTheme.area
    val tiles = buildList<@Composable (Modifier) -> Unit> {
        add { m ->
            val goal = state.waterGoalMl
            AreaTile(
                area.water,
                stringResource(R.string.area_water),
                stringResource(
                    R.string.area_water_summary,
                    ltr(AreaSummaries.liters(state.waterMl)),
                    ltr(AreaSummaries.liters(goal)),
                ),
                actions.onOpenWater,
                actions.onAddDrink?.let { add -> waterPill(state, add) },
                m,
                value = ltr(AreaSummaries.liters(state.waterMl)),
                caption = stringResource(R.string.water_of, ltr(AreaSummaries.liters(goal))),
                filledAction = true,
                sharedKey = SharedKeys.AREA_WATER,
                backdrop = {
                    WaterWave(
                        if (goal > 0) state.waterMl / goal.toFloat() else 0f,
                        area.water.accent.copy(alpha = WAVE_ALPHA),
                        Modifier.matchParentSize(),
                    )
                },
            )
        }
        add { m -> MovementTile(movement, actions, m) }
        add { m ->
            AreaTile(
                area.weight,
                stringResource(R.string.area_weight),
                weightSummary(state),
                actions.onOpenWeight,
                actions.onWeigh?.let { AreaPill(stringResource(R.string.area_quick_weigh), it) },
                m,
                caption =
                    state.weightTrendKg?.let { stringResource(R.string.area_weight_trend_only, ltr(formatKg(it))) }
                        ?: stringResource(R.string.area_weight_none_today),
                sharedKey = SharedKeys.AREA_WEIGHT,
                graphic = state.weightWeek.takeIf { w -> w.count { it != null } >= 2 }?.let { week ->
                    { TileSparkline(week, area.weight.accent) }
                },
            )
        }
        if (state.fasting != app.kalil.core.habits.FastState.Off) add { m -> FastingTile(state, actions, m) }
    }
    AreaTileGrid(columns, tiles, modifier.padding(horizontal = 16.dp))
}

@Composable
private fun MovementTile(movement: app.kalil.ui.movement.MovementUi, actions: HomeAreaActions, modifier: Modifier) {
    val walk = movement.walk?.minutes?.takeIf { it > 0 }?.let { stringResource(R.string.area_movement_week, it) }
        ?: stringResource(R.string.area_movement_none)
    val steps = movement.stepsWeek.lastOrNull()?.takeIf { movement.stepsOn }
    val of = stringResource(R.string.tile_water_of, ltr(formatNumber(movement.stepGoal)))
    AreaTile(
        KalilTheme.area.movement,
        stringResource(R.string.area_movement),
        steps?.let { "${stringResource(R.string.tile_steps)} ${ltr(formatNumber(it))} $of · $walk" } ?: walk,
        actions.onOpenMovement,
        actions.onWorkout?.let { AreaPill(stringResource(R.string.area_quick_workout), it) },
        modifier,
        value = steps?.let { ltr(formatNumber(it)) },
        caption = if (steps != null) of else walk,
        sharedKey = SharedKeys.AREA_MOVEMENT,
    )
}

/**
 * A-17: the fast now — „עד 20:00“ (when this part ends) and its words; „התחל“ while eating, „סיים“ while fasting
 * (with the 1.9.3 confirmation). A cut-off kitchen has no fast to start or end (FastControls, intermittent only),
 * so its tile has no action (questions v1.9.4). Another day (A-21): that day's fast from the history, no action.
 */
@Composable
private fun FastingTile(state: TodayUiState, actions: HomeAreaActions, modifier: Modifier) {
    val fast = state.fasting
    // BUG-166: count from the minute the fast was read at (Today's own ticker), not the header's — two tickers a
    // minute apart drew „עד 19:59“ then „עד 20:00“.
    val now = state.fastAtMinute ?: app.kalil.ui.components.LocalBubbleClock.current.minuteOfDay

    @Composable fun until(inMin: Int) = ltr(clockText(now + inMin))
    val today = state.dayOffset == 0
    val (value, caption) = if (today) {
        when (fast) {
            is app.kalil.core.habits.FastState.Eating ->
                stringResource(R.string.tile_fast_until, until(fast.closesInMin)) to
                    stringResource(R.string.tile_fast_open)
            is app.kalil.core.habits.FastState.Fasting ->
                stringResource(R.string.tile_fast_until, until(fast.opensInMin)) to
                    stringResource(R.string.fast_fasting, fastDuration(fast.fastedMin))
            is app.kalil.core.habits.FastState.Open ->
                stringResource(R.string.tile_fast_until, until(fast.closesInMin)) to
                    stringResource(R.string.fast_kitchen_open)
            is app.kalil.core.habits.FastState.KitchenClosed ->
                stringResource(R.string.tile_fast_until, until(fast.opensInMin)) to
                    stringResource(R.string.fast_kitchen_closed)
            app.kalil.core.habits.FastState.Off -> null to ""
        }
    } else {
        val row = state.fastHistory.firstOrNull { it.day.toString() == state.day }
        row?.let { ltr(app.kalil.ui.components.hoursMinutes(it.item.actualMin)) } to
            (row?.let { stringResource(fastResult(it.item.outcome)) } ?: "—")
    }
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    val pill = actions.fast?.takeIf { today }?.let { a ->
        when (app.kalil.core.habits.FastControls.button(fast)) {
            app.kalil.core.habits.FastControls.Button.START -> AreaPill(
                stringResource(R.string.tile_fast_start),
                a.onStart,
            )
            app.kalil.core.habits.FastControls.Button.END ->
                AreaPill(stringResource(R.string.tile_fast_end), { confirmEnd = true })
            null -> null
        }
    }
    AreaTile(
        KalilTheme.area.fasting,
        stringResource(R.string.more_fasting),
        listOfNotNull(value, caption).joinToString(" · "),
        actions.onOpenFasting,
        pill,
        modifier,
        value = value,
        caption = caption,
        sharedKey = SharedKeys.AREA_FASTING,
    )
    if (confirmEnd) {
        BreakFastDialog(
            onConfirm = {
                confirmEnd = false
                actions.fast?.onEnd?.invoke()
            },
            onDismiss = { confirmEnd = false },
        )
    }
}

private fun fastResult(outcome: app.kalil.core.habits.FastResult): Int = when (outcome) {
    app.kalil.core.habits.FastResult.RUNNING -> R.string.fast_result_running
    app.kalil.core.habits.FastResult.COMPLETED -> R.string.fast_result_completed
    app.kalil.core.habits.FastResult.BROKEN -> R.string.fast_result_broken
    app.kalil.core.habits.FastResult.ENDED -> R.string.fast_result_ended
}

/** „20:00“: a minute of the day (wrapping past midnight), 24 h as the fasting hero shows it. */
private fun clockText(minute: Int): String {
    val m = Math.floorMod(minute, DAY_MINUTES)
    return "%02d:%02d".format(Locale.ROOT, m / HOUR_MINUTES, m % HOUR_MINUTES)
}

private const val DAY_MINUTES = 24 * 60
private const val HOUR_MINUTES = 60
private const val WAVE_ALPHA = 0.22f

/** „ארוחת בוקר 410 · נשנוש 150 · ארוחת צהריים —“: logged meals, "—" for a meal whose time has passed. */
@Composable
internal fun foodSummary(state: TodayUiState): String {
    // T601's :core line: logged meals with their kcal, „—“ for a meal whose time has passed.
    val logged = state.meals.filter { it.state == app.kalil.core.today.SlotState.LOGGED }
        .associate { it.slot to it.kcal }
    val passed = state.meals.filter { it.state == app.kalil.core.today.SlotState.MISSED }.map { it.slot }.toSet()
    val parts = AreaSummaries.food(logged, state.meals.map { it.slot }, passed).map { p ->
        stringResource(
            R.string.area_food_summary_meal,
            stringResource(slotName(p.slot)),
            p.kcal?.let { ltr(formatNumber(it)) } ?: "—",
        )
    }
    return if (parts.isEmpty()) stringResource(R.string.area_food_empty) else parts.joinToString(" · ")
}

@Composable
private fun weightSummary(state: TodayUiState): String {
    val trend = state.weightTrendKg ?: return stringResource(R.string.area_weight_none_today)
    val kg = ltr(formatKg(trend))
    // The last day of the week series is today: weighed in today or not.
    if (state.weightWeek.lastOrNull() == null) return stringResource(R.string.area_weight_last, kg)
    val change = state.weightTrendWeek ?: return stringResource(R.string.area_weight_trend_only, kg)
    val sign = if (change < 0) "−" else "+"
    val signed = app.kalil.ui.components.signedLtr(sign + String.format(Locale.ROOT, "%.1f", abs(change)))
    return stringResource(R.string.area_weight_trend, kg, signed)
}

/** „+330“: his last drink again, one tap, journaled (round 5 Q2, as the 1.8 tile). */
@Composable
private fun waterPill(state: TodayUiState, add: (String, Int, String) -> Unit): AreaPill {
    val last = state.lastDrink ?: app.kalil.core.food.DrinkCups.last(emptyList(), state.cups)!!
    val name = drinkName(last.drink)
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    return AreaPill(
        ltr("+${formatNumber(last.ml)}"),
        {
            haptics.perform(app.kalil.ui.haptics.KalilHaptic.SEGMENT_TICK)
            add(last.drink, last.ml, name)
        },
        stringResource(R.string.drinks_add_again_cd, stringResource(R.string.drinks_amount, name, mlText(last.ml))),
    )
}

const val NEXT_STEP_TAG = "next_step"
