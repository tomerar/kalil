package app.kalil.ui.food

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalil.ui.components.raisedSurface
import app.kalil.ui.components.rememberIdleLoop
import app.kalil.ui.components.trackOnScreen
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

/** 014 T673 (FR-V21): a meal's place on the day's timeline. MISSED = an earlier window with nothing logged. */
enum class TimelineKind { LOGGED, NOW, LATER, MISSED }

/**
 * 014 T673 (FR-V21, ux §2): one meal on Food's timeline — a 40 dp rail (time, dot, line) at the start, the meal's card
 * beside it. Logged: a solid accent dot, a raised card. Now: a brand dot with a mint halo that pulses every 2 s (the
 * idle loop: never off-screen, in the background or under reduce motion), a 2 dp brand outline. Later: an outlined
 * dot and a dashed card — a tap anywhere on it opens Add for that meal ([onLaterTap], labelled [laterLabel]).
 * The rail is decoration: TalkBack reads the meal heading inside the card.
 */
@Composable
internal fun MealTimeline(
    time: String,
    kind: TimelineKind,
    modifier: Modifier = Modifier,
    onLaterTap: (() -> Unit)? = null,
    laterLabel: String? = null,
    content: @Composable () -> Unit,
) {
    val large = LocalDensity.current.fontScale >= LARGE_FONT
    val railWidth = if (large) 48.dp else 40.dp
    Layout(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(TIMELINE_TAG),
        content = {
            Rail(time, kind)
            MealCard(kind, onLaterTap, laterLabel, content)
        },
    ) { measurables, constraints ->
        val rail = railWidth.roundToPx()
        val gap = RAIL_GAP.roundToPx()
        val cardWidth = (constraints.maxWidth - rail - gap).coerceAtLeast(0)
        val card = measurables[1].measure(Constraints(minWidth = cardWidth, maxWidth = cardWidth))
        val railPlaceable = measurables[0].measure(Constraints.fixed(rail, card.height))
        layout(constraints.maxWidth, card.height) {
            railPlaceable.placeRelative(0, 0)
            card.placeRelative(rail + gap, 0)
        }
    }
}

@Composable
private fun Rail(time: String, kind: TimelineKind) {
    val scale = LocalDensity.current.fontScale
    // The time grows at most 1.3× (the ring caption's cap), so „08:00“ stays inside the rail at 200 %.
    val size = (TIME_SP * scale.coerceIn(1f, TIME_CAP) / scale).sp
    val track = MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier.fillMaxSize().testTag(RAIL_TAG).clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            time,
            style = KalilTheme.type.axis.copy(fontSize = size, textAlign = TextAlign.Center),
            color = if (kind == TimelineKind.NOW) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = 12.dp),
        )
        Spacer(Modifier.height(6.dp))
        Dot(kind)
        Box(Modifier.padding(top = 4.dp).width(2.dp).weight(1f).background(track))
    }
}

@Composable
private fun Dot(kind: TimelineKind) {
    val colors = MaterialTheme.colorScheme
    when (kind) {
        TimelineKind.LOGGED -> Box(Modifier.size(14.dp).background(KalilTheme.area.food.accent, CircleShape))
        TimelineKind.NOW -> {
            val loop = rememberIdleLoop(PULSE_MILLIS)
            val halo = colors.primaryContainer
            Box(
                Modifier.size(28.dp).trackOnScreen(loop).drawBehind {
                    val dot = 8.dp.toPx()
                    // The still halo (also what reduce motion shows), then the ring that leaves it every 2 s.
                    drawCircle(halo, radius = dot + 5.dp.toPx())
                    val p = loop.phase
                    if (p > 0f) {
                        drawCircle(
                            halo.copy(alpha = (1f - p) * PULSE_ALPHA),
                            radius = dot + 5.dp.toPx() + PULSE_GROW.toPx() * p,
                            style = Stroke(2.dp.toPx()),
                        )
                    }
                },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(16.dp).background(colors.primary, CircleShape)) }
        }
        TimelineKind.LATER, TimelineKind.MISSED -> Box(
            Modifier.size(12.dp).clip(CircleShape).background(colors.background)
                .drawBehind { drawCircle(colors.onSurfaceVariant, style = Stroke(2.dp.toPx())) },
        )
    }
}

@Composable
private fun MealCard(
    kind: TimelineKind,
    onLaterTap: (() -> Unit)?,
    laterLabel: String?,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (kind == TimelineKind.LATER) {
        val dash = colors.outlineVariant
        Box(
            Modifier.fillMaxWidth().heightIn(min = LATER_MIN).testTag(LATER_CARD_TAG).clip(CardShape)
                .then(
                    if (onLaterTap != null) {
                        Modifier.clickable(role = Role.Button, onClickLabel = laterLabel, onClick = onLaterTap)
                    } else {
                        Modifier
                    },
                )
                .drawBehind {
                    val w = 2.dp.toPx()
                    inset(w / 2) {
                        drawOutline(
                            CardShape.createOutline(size, layoutDirection, this),
                            dash,
                            style = Stroke(
                                w,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                            ),
                        )
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) { content() }
        return
    }
    val card = raisedSurface()
    Surface(
        shape = CardShape,
        color = card,
        border = if (kind == TimelineKind.NOW) BorderStroke(2.dp, colors.primary) else null,
        modifier = Modifier.fillMaxWidth().testTag(if (kind == TimelineKind.NOW) NOW_CARD_TAG else MEAL_CARD_TAG),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(app.kalil.ui.components.LocalEntryRowColor provides card) {
            Box(Modifier.padding(vertical = 6.dp)) { content() }
        }
    }
}

/** The „עכשיו“ chip beside the now meal's name (mint, like the FAB). */
@Composable
internal fun NowChip() {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(horizontal = 8.dp).testTag(NOW_CHIP_TAG),
    ) {
        Text(
            androidx.compose.ui.res.stringResource(app.kalil.R.string.meal_now),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

const val TIMELINE_TAG = "food_timeline"
const val RAIL_TAG = "food_timeline_rail"
const val NOW_CARD_TAG = "food_now_card"
const val LATER_CARD_TAG = "food_later_card"
const val MEAL_CARD_TAG = "food_meal_card"
const val NOW_CHIP_TAG = "food_now_chip"

/** The now dot's pulse: one ring every 2 s (ux §2 motion). */
const val PULSE_MILLIS = 2_000L
private const val PULSE_ALPHA = 0.8f
private val PULSE_GROW = 8.dp
private val RAIL_GAP = 8.dp

/** A later card is one 48 dp target at least, with room for the rail's time and dot. */
private val LATER_MIN = 56.dp
private const val TIME_SP = 12f
private const val TIME_CAP = 1.3f
private const val LARGE_FONT = 1.3f
