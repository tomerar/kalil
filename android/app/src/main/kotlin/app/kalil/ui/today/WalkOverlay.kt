package app.kalil.ui.today

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.nextStepButtonColors
import app.kalil.ui.components.nextStepTextColors
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.rememberReduceMotion

/** The places the walk points at: published by Today's Food part and the frame's pill (plan §5.1). */
enum class WalkAnchor { FOOD_PART, FOOD_NAV, NAV_PILL, DEMO_BAR }

/**
 * 014 T692 (FR-V51, D12-01, A-11; plan §5.1, ux §15): the „הראה לי“ walk — three anchored cards (Today's Food part,
 * the „אוכל“ nav item, a demo change bar above the pill) with the 1.9.0 tips' words (`coach_1…3`). It lives in memory
 * only and **writes nothing** (SC-V9): the demo bar is a picture, never `ChangeWriter`; the one "seen" mark is the
 * caller's (`WhatMovedSource.done` in `DeviceLocalStore`, What's new's own `whats_new_seen`).
 */
@Stable
class WalkState {
    internal val anchors = mutableStateMapOf<WalkAnchor, Rect>()

    /** 0 = no walk; 1…[STEPS] = the step on screen. */
    var step by mutableIntStateOf(0)
        private set
    private var onEnd: (() -> Unit)? = null

    fun start(onEnd: () -> Unit = {}) {
        this.onEnd = onEnd
        step = 1
    }

    internal fun next() {
        if (step < STEPS) step++ else end()
    }

    /** „סיום“, back or the last step's „הבנתי“: the walk ends at any step. */
    internal fun end() {
        step = 0
        val done = onEnd
        onEnd = null
        done?.invoke()
    }

    internal fun publish(anchor: WalkAnchor, bounds: Rect) {
        if (anchors[anchor] != bounds) anchors[anchor] = bounds
    }

    /** What [step] points at (null = no walk). */
    internal fun anchorOf(step: Int): WalkAnchor? = when (step) {
        0 -> null
        1 -> WalkAnchor.FOOD_PART
        2 -> WalkAnchor.FOOD_NAV
        else -> WalkAnchor.DEMO_BAR
    }

    companion object {
        const val STEPS = 3

        /** BUG-191: a rotation keeps the step; the end callback is not saved (the caller re-attaches its own). */
        val Saver: Saver<WalkState, Int> =
            Saver(save = { it.step }, restore = { s -> WalkState().also { it.step = s } })
    }
}

/** The frame's walk; null outside the frame (a screen alone in a test: „הראה לי“ keeps the in-place tips, A-11). */
val LocalWalk = staticCompositionLocalOf<WalkState?> { null }

/** Publishes this node's bounds as [anchor] while the frame has a walk (forgotten when the node leaves). */
@Composable
fun walkAnchor(anchor: WalkAnchor): Modifier {
    val walk = LocalWalk.current ?: return Modifier
    DisposableEffect(walk, anchor) { onDispose { walk.anchors.remove(anchor) } }
    // BUG-185: the step's anchor comes on screen first (a long Today: the Food part was below the fold, no hole).
    val view = remember { BringIntoViewRequester() }
    val pointed = walk.anchorOf(walk.step) == anchor
    LaunchedEffect(pointed) { if (pointed) view.bringIntoView() }
    return Modifier.bringIntoViewRequester(view).onGloballyPositioned { walk.publish(anchor, it.boundsInRoot()) }
}

/**
 * The walk over the whole frame: a 45 % scrim with a cut-out around the step's anchor, the anchored card (ink, corner
 * 20) and, on step 3, the demo bar. TalkBack: the frame under it is hidden while it shows (the walk is modal); the
 * card is announced (a polite live region) and the next node is the anchor itself. Reduce motion: the card just
 * appears; otherwise it springs in (scale and fade, never a slide).
 */
@Composable
fun WalkOverlay(walk: WalkState) {
    val step = walk.step
    if (step == 0) return
    BackHandler { walk.end() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val hole = walk.anchorOf(step)?.let { walk.anchors[it] }?.translate(-origin)
    Box(
        Modifier
            .fillMaxSize()
            .testTag(WALK_TAG)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .semantics { isTraversalGroup = true },
    ) {
        val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA)
        val radius = with(density) { HOLE_RADIUS.toPx() }
        val pad = with(density) { HOLE_PAD.toPx() }
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .pointerInput(Unit) { detectTapGestures {} }, // the screen under the walk takes no tap
        ) {
            drawRect(scrim)
            hole?.inflate(pad)?.let {
                drawRoundRect(Color.Black, it.topLeft, it.size, CornerRadius(radius), blendMode = BlendMode.Clear)
            }
        }
        // Laid out from the first step (unseen, out of the tree) so step 3's card lands at once — never a second jump.
        DemoBar(walk, origin, shown = step == WalkState.STEPS)
        // TalkBack: after the card, the anchor (its own words) — "focus moves to its anchor".
        when (step) {
            1 -> stringResource(R.string.area_quick_add_cd)
            2 -> stringResource(R.string.nav_food)
            else -> null
        }?.let { label -> hole?.let { AnchorNode(it, label) } }
        WalkCard(walk, step, hole)
    }
}

@Composable
private fun AnchorNode(hole: Rect, label: String) {
    Box(
        Modifier
            .layout { m, c ->
                val w = hole.width.toInt().coerceAtLeast(0)
                val h = hole.height.toInt().coerceAtLeast(0)
                val p = m.measure(Constraints.fixed(w, h))
                layout(c.maxWidth, c.maxHeight) { p.place(hole.left.toInt(), hole.top.toInt()) }
            }
            .semantics {
                contentDescription = label
                traversalIndex = 1f
            },
    )
}

/** Step 3's picture of a change bar, just above the pill: fake words, no buttons, no journal (SC-V9). */
@Composable
private fun DemoBar(walk: WalkState, origin: Offset, shown: Boolean) {
    val pill = walk.anchors[WalkAnchor.NAV_PILL]?.translate(-origin)
    val density = LocalDensity.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .layout { m, c ->
                val gutter = with(density) { GUTTER.roundToPx() }
                val p = m.measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = c.maxWidth - 2 * gutter))
                val bottom = pill?.top?.toInt() ?: (c.maxHeight - with(density) { NO_PILL.roundToPx() })
                layout(c.maxWidth, c.maxHeight) {
                    p.place(gutter, bottom - with(density) { BAR_GAP.roundToPx() } - p.height)
                }
            }
            .then(walkAnchor(WalkAnchor.DEMO_BAR))
            .then(if (shown) Modifier.testTag(WALK_DEMO_TAG) else Modifier.alpha(0f).clearAndSetSemantics {}),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.walk_demo_bar),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp).semantics { traversalIndex = 1f },
            )
        }
    }
}

@Composable
private fun WalkCard(walk: WalkState, step: Int, hole: Rect?) {
    val density = LocalDensity.current
    val reduce = rememberReduceMotion()
    val scale = remember(step) { Animatable(if (reduce) 1f else ENTER_SCALE) }
    LaunchedEffect(step, reduce) { if (!reduce) scale.animateTo(1f, KalilMotion.Spatial.fast()) else scale.snapTo(1f) }
    val primary = remember { FocusRequester() }
    LaunchedEffect(step) { runCatching { primary.requestFocus() } }
    val text = stringResource(TIP_TEXT[step - 1])
    // BUG-185: the card keeps out of the status and navigation bars (the walk is drawn edge to edge).
    val safe = WindowInsets.safeDrawing
    Surface(
        shape = RoundedCornerShape(CARD_RADIUS),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
        modifier = Modifier
            .layout { m, c ->
                val gutter = with(density) { GUTTER.roundToPx() }
                val gap = with(density) { CARD_GAP.roundToPx() }
                val p = m.measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = c.maxWidth - 2 * gutter))
                val top = safe.getTop(this) + gutter
                val bottom = c.maxHeight - safe.getBottom(this) - gutter
                val y = when {
                    hole == null -> (c.maxHeight - p.height) / 2
                    hole.center.y > c.maxHeight / 2f -> hole.top.toInt() - gap - p.height
                    else -> hole.bottom.toInt() + gap
                }.coerceIn(top, (bottom - p.height).coerceAtLeast(top))
                layout(c.maxWidth, c.maxHeight) { p.place(IntOffset(gutter, y)) }
            }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = scale.value
            }
            .testTag(WALK_CARD_TAG)
            .semantics { traversalIndex = 0f },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val counter = stringResource(R.string.coach_step, formatNumber(step), formatNumber(WalkState.STEPS))
            Text(
                counter,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clearAndSetSemantics {},
            )
            // Announced as one line: „טיפ 1 מתוך 3: …“.
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics {
                    contentDescription = "$counter: $text"
                    liveRegion = LiveRegionMode.Polite
                },
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
            ) {
                val last = step == WalkState.STEPS
                if (!last) {
                    TextButton(
                        onClick = walk::end,
                        colors = nextStepTextColors(),
                        modifier = Modifier.heightIn(min = 48.dp).testTag(WALK_END_TAG),
                    ) { Text(stringResource(R.string.coach_done)) }
                }
                Button(
                    onClick = { walk.next() },
                    colors = nextStepButtonColors(),
                    modifier = Modifier.heightIn(min = 48.dp).focusRequester(primary),
                ) { Text(stringResource(if (last) R.string.coach_done else R.string.coach_next_tip)) }
            }
        }
    }
}

const val WALK_TAG = "walk"
const val WALK_CARD_TAG = "walk_card"
const val WALK_DEMO_TAG = "walk_demo_bar"
const val WALK_END_TAG = "walk_end"
private val TIP_TEXT = listOf(R.string.coach_1, R.string.coach_2, R.string.coach_3)
private const val SCRIM_ALPHA = 0.45f
private const val ENTER_SCALE = 0.92f
private val CARD_RADIUS = 20.dp
private val HOLE_RADIUS = 20.dp
private val HOLE_PAD = 6.dp
private val GUTTER = 16.dp
private val CARD_GAP = 12.dp
private val BAR_GAP = 8.dp
private val NO_PILL = 96.dp
