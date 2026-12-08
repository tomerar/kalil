package app.kalil.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.core.food.roundKcal
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReduceMotion

/** 014 T666 (FR-V20): the calorie ring — what it fills to, the number it counts to and what TalkBack says. */
@Immutable
data class CalorieRingUi(
    /** eaten ÷ target; above 1 the over-lap continues in the same accent (FR-V01). */
    val progress: Float,
    /** kcal left, or kcal over the target (never with a minus). */
    val kcal: Int,
    val caption: String,
    val contentDescription: String,
)

/** 014 T666 (A-3): a macro ring — only for a macro with a stored target (protein, `ProfileEntity.proteinTargetG`). */
@Immutable
data class MacroRingUi(
    val name: String,
    val grams: Int,
    val target: Int,
    val amount: String,
    val contentDescription: String,
    val color: Color,
    val track: Color,
)

/**
 * 014 T666 (FR-V20, A-3, design-system §R): the calorie ring (150 dp, stroke 15) with its count, beside the macro
 * rings (42 dp, stroke 6) with name and grams. Kalil stores no carbs or fat target, so only protein can show (A-3).
 * - Over target: the ring is full and the over-lap is the same accent at 40 % (`KalilRing`); no minus, no red.
 * - Motion: on first show the rings fill from 0 and the number counts up from 0; on a change from the old value. The
 *   fill is the value spring and the count `countUp` — neither overshoots. Reduce motion: both snap.
 * - 200 % font: the macro rings stay beside the calorie ring while their words fit, else wrap under it (FR-V20:
 *   never cut; the hero stays as short as it can).
 * - TalkBack: the calorie ring's sentence, then each macro ring's („Protein 85 of 140 grams“), in that order.
 */
@Composable
fun RingCluster(
    calories: CalorieRingUi,
    macros: List<MacroRingUi>,
    modifier: Modifier = Modifier,
    /** Under the calorie ring (the pending-photos line). */
    under: @Composable ColumnScope.() -> Unit = {},
) {
    val large = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    val food = KalilTheme.area.food
    val reduced = rememberReduceMotion()
    // The first show fills from 0; once seen (also after scrolling away and back) a change starts from the old value.
    var seen by rememberSaveable { mutableStateOf(false) }
    val target = calories.progress.coerceAtLeast(0f)
    val fill = remember { Animatable(if (seen) target else 0f) }
    val count = remember { Animatable(if (seen) calories.kcal.toFloat() else 0f) }
    // While the cold-start blink covers the app the rings wait at 0, so he sees them fill (013 A-14).
    val hold = app.kalil.ui.LocalColdStartBlinking.current
    // Nobody watches an unfocused window (a widget or reminder start, a dialog on top): the rings show the value at
    // once, as under reduce motion, and the motion plays only where he can see it (BUG-135).
    val still = reduced || !LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(target, still, hold) {
        if (hold) return@LaunchedEffect
        if (still) fill.snapTo(target) else fill.animateTo(target, KalilMotion.ringFill(reduced = false))
        seen = true
    }
    LaunchedEffect(calories.kcal, still, hold) {
        if (hold) return@LaunchedEffect
        val kcal = calories.kcal.toFloat()
        if (still) count.snapTo(kcal) else count.animateTo(kcal, KalilMotion.countUp(reduced = false))
    }
    // Test-only readings of the drawn fill and count (no accessibility meaning: TalkBack reads the sentences).
    val readings = Modifier.semantics {
        this[RingFillKey] = fill.value
        this[RingCountKey] = count.value
    }
    val ring: @Composable () -> Unit = {
        Column(readings, horizontalAlignment = Alignment.CenterHorizontally) {
            KalilRing(
                progress = fill.value,
                value = formatNumber(count.value.toDouble().roundKcal()),
                unit = "",
                caption = calories.caption,
                contentDescription = calories.contentDescription,
                color = food.accent,
                trackColor = food.track,
                size = CALORIE_RING,
                strokeWidth = CALORIE_STROKE,
                hero = true,
                heroStyle = KalilTheme.type.heroNumber,
                animate = false,
            )
            under()
        }
    }
    val macroColumn: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) { macros.forEach { MacroRing(it) } }
    }
    if (large) {
        // 200 %: the macro rings stay beside the calorie ring while their words fit, else they wrap under it — never
        // cut, and the hero stays as short as it can (the tiles below keep their place).
        FlowRow(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ring()
            if (macros.isNotEmpty()) macroColumn(Modifier)
        }
    } else {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ring()
            macroColumn(Modifier.weight(1f).padding(start = 16.dp))
        }
    }
}

@Composable
private fun MacroRing(m: MacroRingUi) {
    val reduced = rememberReduceMotion()
    val progress = if (m.target > 0) m.grams.toFloat() / m.target else 0f
    var seen by rememberSaveable { mutableStateOf(false) }
    val fill = remember { Animatable(if (seen) progress else 0f) }
    val hold = app.kalil.ui.LocalColdStartBlinking.current
    val still = reduced || !LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(progress, still, hold) {
        if (hold) return@LaunchedEffect
        if (still) fill.snapTo(progress) else fill.animateTo(progress, KalilMotion.ringFill(reduced = false))
        seen = true
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KalilRing(
            progress = fill.value,
            value = "",
            unit = "",
            caption = "",
            contentDescription = m.contentDescription,
            color = m.color,
            trackColor = m.track,
            size = MACRO_RING,
            strokeWidth = MACRO_STROKE,
            animate = false,
        )
        // The words are drawn; TalkBack reads the ring's sentence once (the words repeat it).
        Column(Modifier.clearAndSetSemantics {}) {
            Text(m.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Text(
                m.amount,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The brightest surface: white on cream in light, a raised tone in dark (design-system §R). */
@Composable
fun raisedSurface(): Color = MaterialTheme.colorScheme.let {
    if (it.background.luminance() > HALF) it.surfaceContainerLowest else it.surfaceContainer
}

/** 014 T666: the calorie ring's drawn fill (1 = target) — read by the frame tests. */
val RingFillKey = SemanticsPropertyKey<Float>("RingFill")

/** 014 T666: the calorie ring's counted number (kcal) — read by the frame tests. */
val RingCountKey = SemanticsPropertyKey<Float>("RingCount")

private const val HALF = 0.5f

private val CALORIE_RING = 150.dp
private val CALORIE_STROKE = 15.dp
private val MACRO_RING = 42.dp
private val MACRO_STROKE = 6.dp

@KalilPreviews
@Composable
private fun RingClusterPreview() = KalilTheme {
    RingCluster(
        CalorieRingUi(0.58f, 820, "kcal left", "820 kilocalories left of 1,950"),
        listOf(
            MacroRingUi(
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
}
