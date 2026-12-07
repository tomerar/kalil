package app.kalil.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.kalil.core.brand.BubbleEvent
import app.kalil.core.brand.BubbleMoods
import app.kalil.core.brand.SaveMomentEffects
import app.kalil.core.brand.SaveMoments
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay

/** One save's moment on screen: a new [id] per save, so the same kind twice plays twice. */
@Immutable
data class Moment(val id: Int, val effects: SaveMomentEffects)

/**
 * 014 T671 (FR-V40, D-105; plan §2 `SaveMoment`): the save moment's controller — the FAB's „+“ → ✓ and the header
 * bubble's hop for [BubbleMoods.HOP_MILLIS]. It is fed by the journal ([app.kalil.ui.changes.ChangeBarViewModel]
 * `moments`) and by the fast's own controls ([fast], A-5: not journaled). It writes nothing, plays no haptic (the save
 * plays its one CONFIRM) and leaves the change bar as it is; under reduce motion nothing reads it (only the change bar
 * shows).
 *
 * Inside Add the FAB and the header are not on screen: the frame holds the moment ([holdForAdd]; Add's rows show ✓
 * and its tray pulses instead) and plays the hop once, on the screen „סיום“ returns to.
 */
@Stable
class SaveMomentController {
    var current: Moment? by mutableStateOf(null)
        private set
    private var seq = 0
    private var holding = false
    private var held: SaveMomentEffects? = null

    fun fire(effects: SaveMomentEffects) {
        if (holding) {
            // The last save's bubble wins; the FAB is not on screen in Add, so the return plays the hop only.
            held = SaveMomentEffects(fab = false, bubble = effects.bubble ?: held?.bubble)
            return
        }
        current = Moment(++seq, effects)
    }

    /** A-5 (D-88): a fast started or ended from its own controls — the hop only. */
    fun fast() = fire(SaveMoments.FAST)

    /**
     * [inAdd] true: the add flow is on screen and saves wait. False: the flow left („סיום“ or Back) — its saves' hop
     * plays once, now, on the screen it returned to.
     */
    fun holdForAdd(inAdd: Boolean) {
        if (inAdd == holding) return
        holding = inAdd
        if (inAdd) return
        val waiting = held ?: return
        held = null
        if (waiting.bubble != null) current = Moment(++seq, waiting)
    }

    internal fun end(id: Int) {
        if (current?.id == id) current = null
    }
}

/** The frame's controller; null outside the app's frame (a screen alone in a test or a preview plays no moment). */
val LocalSaveMoment = staticCompositionLocalOf<SaveMomentController?> { null }

/** Provides [controller] and ends each moment [BubbleMoods.HOP_MILLIS] after it starts (1.8 s, FR-V13). */
@Composable
fun ProvideSaveMoment(controller: SaveMomentController, content: @Composable () -> Unit) {
    val moment = controller.current
    LaunchedEffect(moment?.id) {
        val m = moment ?: return@LaunchedEffect
        delay(BubbleMoods.HOP_MILLIS)
        controller.end(m.id)
    }
    CompositionLocalProvider(LocalSaveMoment provides controller, content = content)
}

/** The moment on screen now, or null — always null under reduce motion (FR-V40: only the change bar shows). */
@Composable
fun rememberSaveMoment(): Moment? {
    val controller = LocalSaveMoment.current ?: return null
    if (rememberReduceMotion()) return null
    return controller.current
}

/** The header bubble's one-shot event (FR-V13): NICE_JOB after a logging save, CLOSED after a closed day. */
@Composable
fun saveMomentBubble(): BubbleEvent? = rememberSaveMoment()?.effects?.bubble

/**
 * The bubble's hop: one small rise and fall when a moment with a bubble event starts. A graphics layer only (no
 * layout moves); nothing under reduce motion ([rememberSaveMoment] is null there).
 */
fun Modifier.saveHop(): Modifier = composed {
    val moment = rememberSaveMoment()?.takeIf { it.effects.bubble != null }
    val lift = remember { Animatable(0f) }
    val px = with(LocalDensity.current) { HOP_HEIGHT.toPx() }
    LaunchedEffect(moment?.id) {
        if (moment == null) {
            lift.snapTo(0f)
            return@LaunchedEffect
        }
        lift.animateTo(1f, tween(HOP_UP_MILLIS))
        lift.animateTo(0f, KalilMotion.Spatial.default())
    }
    graphicsLayer { translationY = -lift.value * px }
}

private val HOP_HEIGHT = 8.dp
private const val HOP_UP_MILLIS = 140

/**
 * Inside Add (FR-V40, ux §3): a row's „+“ turning into ✓ — a quarter turn in on the spatial spring when [checked]
 * becomes true (not when the row first shows already checked). A graphics layer; nothing under reduce motion.
 */
fun Modifier.checkTurn(checked: Boolean): Modifier = composed {
    val reduced = rememberReduceMotion()
    val turn = remember { Animatable(0f) }
    var was by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        val turnsIn = checked && !was
        was = checked
        if (!turnsIn || reduced) return@LaunchedEffect
        turn.snapTo(-QUARTER_TURN)
        turn.animateTo(0f, KalilMotion.Spatial.default())
    }
    graphicsLayer { rotationZ = turn.value }
}

/**
 * Inside Add (FR-V40, ux §3): the tray count's pulse — one small grow and settle each time [count] goes up. A graphics
 * layer (no layout moves); nothing under reduce motion.
 */
fun Modifier.countPulse(count: Int): Modifier = composed {
    val reduced = rememberReduceMotion()
    val grow = remember { Animatable(0f) }
    var was by remember { mutableStateOf(count) }
    LaunchedEffect(count) {
        val up = count > was
        was = count
        if (!up || reduced) return@LaunchedEffect
        grow.animateTo(1f, tween(PULSE_UP_MILLIS))
        grow.animateTo(0f, KalilMotion.Effects.default())
    }
    graphicsLayer {
        val s = 1f + grow.value * PULSE_SCALE
        scaleX = s
        scaleY = s
    }
}

private const val QUARTER_TURN = 90f
private const val PULSE_UP_MILLIS = 120
private const val PULSE_SCALE = 0.08f
