package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.journal.AreaSummaries
import app.kalil.core.model.MealSlot
import app.kalil.ui.components.AreaCard
import app.kalil.ui.components.AreaPill
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.HeroShape
import app.kalil.ui.theme.KalilTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
    Surface(
        shape = HeroShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.fillMaxWidth().testTag(NEXT_STEP_TAG),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (usual != null) {
                    val kcal = ltr(formatNumber(usual.kcal))
                    val cd = stringResource(R.string.next_usual_cd, usual.name, kcal)
                    Button(
                        onClick = { onUsual(usual) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
                    ) {
                        Text(
                            stringResource(R.string.next_usual, app.kalil.ui.components.isolate(usual.name), kcal),
                            maxLines = 2,
                        )
                    }
                    TextButton(onClick = { onAddFood(slot) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.next_other))
                    }
                } else {
                    Button(onClick = { onAddFood(slot) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            slot?.let { stringResource(R.string.next_log_meal, stringResource(slotName(it))) }
                                ?: stringResource(R.string.area_quick_add_cd),
                        )
                    }
                }
                onSnap?.let { snap ->
                    TextButton(onClick = snap, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.PhotoCamera, null, Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.action_snap))
                    }
                }
            }
        }
    }
}

/** What home's area cards do; null = that card's pill is hidden (a past or planned day, ux §2.3, A-15). */
class HomeAreaActions(
    val onOpenFood: () -> Unit = {},
    val onAddFood: (() -> Unit)? = null,
    /** D-94 (T612a): on a closed day the Food pill reads „היום סגור ✓ · פתח מחדש“ and reopens it (one tap). */
    val onReopenFood: (() -> Unit)? = null,
    val onOpenWater: () -> Unit = {},
    val onAddDrink: ((String, Int, String) -> Unit)? = null,
    val onOpenWeight: () -> Unit = {},
    val onWeigh: (() -> Unit)? = null,
    val onOpenMovement: () -> Unit = {},
    val onWorkout: (() -> Unit)? = null,
)

/** ux §2.2: Food · Water · Weight · Movement, equal weight, fixed order (Medication follows, while it is on). */
@Composable
internal fun HomeAreaCards(
    state: TodayUiState,
    movement: app.kalil.ui.movement.MovementUi,
    actions: HomeAreaActions,
    modifier: Modifier = Modifier,
) {
    val colors = KalilTheme.data
    Column(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AreaCard(
            Icons.Rounded.Restaurant,
            stringResource(R.string.area_food),
            foodSummary(state),
            actions.onOpenFood,
            actions.onReopenFood?.takeIf { state.dayComplete }?.let {
                AreaPill(stringResource(R.string.day_locked_pill), it, stringResource(R.string.day_locked_cd))
            } ?: actions.onAddFood?.let {
                AreaPill(stringResource(R.string.area_quick_add), it, stringResource(R.string.area_quick_add_cd))
            },
            tint = colors.calories,
        )
        AreaCard(
            Icons.Rounded.WaterDrop,
            stringResource(R.string.area_water),
            stringResource(
                R.string.area_water_summary,
                ltr(AreaSummaries.liters(state.waterMl)),
                ltr(AreaSummaries.liters(state.waterGoalMl)),
            ),
            actions.onOpenWater,
            actions.onAddDrink?.let { add -> waterPill(state, add) },
            tint = colors.water,
        )
        AreaCard(
            Icons.Rounded.MonitorWeight,
            stringResource(R.string.area_weight),
            weightSummary(state),
            actions.onOpenWeight,
            actions.onWeigh?.let { AreaPill(stringResource(R.string.area_quick_weigh), it) },
            tint = colors.weightTrend,
        )
        AreaCard(
            Icons.AutoMirrored.Rounded.DirectionsRun,
            stringResource(R.string.area_movement),
            movement.walk?.minutes?.takeIf { it > 0 }?.let { stringResource(R.string.area_movement_week, it) }
                ?: stringResource(R.string.area_movement_none),
            actions.onOpenMovement,
            actions.onWorkout?.let { AreaPill(stringResource(R.string.area_quick_workout), it) },
            tint = colors.movement,
        )
    }
}

/** „ארוחת בוקר 410 · נשנוש 150 · ארוחת צהריים —“: logged meals, "—" for a meal whose time has passed. */
@Composable
private fun foodSummary(state: TodayUiState): String {
    // T601's :core line: logged meals with their kcal, „—“ for a meal whose time has passed.
    val logged = state.meals.filter { it.state == app.kalil.core.today.SlotState.LOGGED }
        .associate { it.slot to it.kcal.toDouble().roundToInt() }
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
