package app.kalil.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.kalil.R
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 013 FR-B04 (plan §2, A-21, A-29): the closed set of bubble pictures. Each kind is one WebP exported by
 * `android/scripts/export_bubble.py` from `docs/brand/bubble/chatgpt/`. REMINDERS is not placed, so it is not exported
 * and has no kind (A-29); BREAK uses the calm SLEEPY art (A-21; the suitcase reads as travel).
 */
enum class BubbleKind(
    @DrawableRes val drawable: Int,
) {
    WELCOME(R.drawable.bubble_welcome),
    MORNING(R.drawable.bubble_morning),
    NICE_JOB(R.drawable.bubble_nice_job),
    NUDGE(R.drawable.bubble_nudge),
    OOPS(R.drawable.bubble_oops),
    THINKING(R.drawable.bubble_thinking),
    CLOSED(R.drawable.bubble_closed),
    GLOW(R.drawable.bubble_glow),
    SAFE(R.drawable.bubble_safe),
    SLEEPY(R.drawable.bubble_sleepy),
    FOOD(R.drawable.bubble_food),
    WATER(R.drawable.bubble_water),
    WEIGHT(R.drawable.bubble_weight),
    MOVEMENT(R.drawable.bubble_movement),
    PROGRESS(R.drawable.bubble_progress),
    FASTING(R.drawable.bubble_fasting),
    PHOTO(R.drawable.bubble_photo),
    BACKUP(R.drawable.bubble_backup),
    WATCH(R.drawable.bubble_watch),
    CRAVING(R.drawable.bubble_craving),
    SICK_DAY(R.drawable.bubble_sick_day),
    BREAK(R.drawable.bubble_sleepy),
    SETTINGS(R.drawable.bubble_settings),
}

/**
 * FR-B04 / design-system §Q: SMALL beside Settings place titles, HEADER in the screen headers (014 FR-V12, D-104),
 * MEDIUM in sheets and cards, LARGE in empty states.
 */
enum class BubbleSize(val size: Dp) {
    SMALL(40.dp),
    HEADER(56.dp),
    MEDIUM(72.dp),
    LARGE(160.dp),
}

/**
 * Screenshot seam: the golden harness turns the float off, so every capture shows the rest pose (phase 0) — the first
 * frame a person sees — however many frames an earlier test let run. Production never sets it.
 */
internal val LocalBubbleMotion = staticCompositionLocalOf { true }

/**
 * 013 SC-B3: marks every bubble in the semantics tree so a test can walk each placement (the bubble's kind, never a
 * label — TalkBack does not read custom keys, so the bubble stays decorative).
 */
internal val BubbleKindKey = SemanticsPropertyKey<BubbleKind>("KalilBubble")

/**
 * Test seam (SC-B2): called once per animation frame, so a frame-clock test can prove "no frames". When set, the float
 * runs on the plain frame clock (the compose test rule cancels infinite animations); production never sets it.
 */
internal val LocalBubbleFrameObserver = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * The Kalil bubble (013 FR-B04, P16, design-system §Q): one picture, a slow idle float of ±2 % of its size over 3 s
 * and, for GLOW only, a soft alpha pulse. Nothing moves under reduce-motion, while it is off-screen (fully clipped)
 * or while the app is in the background — no frame is even requested then (SC-B2).
 *
 * Decorative by default ([contentDescription] null: TalkBack skips it). Pass a description from copy.md only when
 * the bubble carries a state no text near it says. Callers keep it away from calorie, weight, protein and BMI numbers
 * and off medication screens (SC-B3); the art is not mirrored in RTL (it has no direction).
 */
@Composable
fun KalilBubble(
    kind: BubbleKind,
    size: BubbleSize,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    animate: Boolean = true,
) {
    val reduced = rememberReduceMotion()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var onScreen by remember { mutableStateOf(false) }
    val visible = onScreen && lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val active = animate && LocalBubbleMotion.current && !reduced && visible
    val observer = LocalBubbleFrameObserver.current
    var phase by remember { mutableFloatStateOf(0f) } // 0…1 over one 3 s cycle; read in the draw layer only
    LaunchedEffect(active) {
        if (!active) {
            phase = 0f
            return@LaunchedEffect
        }
        var start = -1L
        val frame: (Long) -> Unit = { now ->
            if (start < 0) start = now
            phase = ((now - start) % CYCLE_MILLIS) / CYCLE_MILLIS.toFloat()
            observer?.invoke()
        }
        while (true) {
            // An infinite animation: UI tests' policy cancels it, so `waitForIdle` never waits on the float. Only the
            // frame-clock test (which sets the observer) runs it on the plain frame clock to count frames.
            if (observer == null) withInfiniteAnimationFrameMillis(frame) else withFrameMillis(frame)
            // A 1 ms yield between frames: on a device the next vsync follows anyway; a paused test looper
            // (Robolectric, screenshots) runs only what is due now, so its idle() ends instead of looping on frames.
            delay(1)
        }
    }
    val glow = kind == BubbleKind.GLOW
    val painter = painterResource(kind.drawable)
    // DS-2 (brand README): on a light surface the cream bubble gets a 1 dp ink outline at 12 % — drawn here, never
    // baked into the art. The outline follows the picture's own edge (its alpha), so props are outlined too.
    val outline = MaterialTheme.colorScheme.surface.luminance() > LIGHT_SURFACE
    val ink = app.kalil.ui.theme.BrandInk
    Image(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier
            .size(size.size)
            .semantics { this[BubbleKindKey] = kind }
            .onGloballyPositioned {
                val b = it.boundsInWindow()
                onScreen = b.width > 0f && b.height > 0f
            }
            .graphicsLayer {
                val angle = 2 * PI * phase
                translationY = (-sin(angle) * FLOAT_FRACTION * size.size.toPx()).toFloat()
                if (glow) alpha = (1 - GLOW_DEPTH * (1 - cos(angle)) / 2).toFloat()
            }
            .then(if (outline) Modifier.bubbleOutline(painter, ink) else Modifier),
    )
}

/**
 * 013 FR-B07 (design-system §Q): the wordmark „קליל“ / "Kalil" in Rubik ExtraBold over the tagline „קליל. ושבע.“ —
 * only on the welcome, onboarding and About. The wordmark is the app's name (a heading: TalkBack reads it once).
 */
@Composable
fun KalilWordmark(modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.tagline),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 013 A-3, A-20 (design-system §Q): a title with its companion at the start side — area headers and Settings places
 * (SMALL), the close-day and photo sheets (MEDIUM, a [heading]; review PT-10: one row for all). Without a bubble it is
 * the plain title.
 */
@Composable
fun BubbleTitle(
    title: String,
    bubble: BubbleKind?,
    modifier: Modifier = Modifier,
    size: BubbleSize = BubbleSize.SMALL,
    style: TextStyle = LocalTextStyle.current,
    heading: Boolean = false,
) {
    val text: @Composable () -> Unit = {
        Text(title, style = style, modifier = if (heading) Modifier.semantics { heading() } else Modifier)
    }
    if (bubble == null) {
        Box(modifier) { text() }
        return
    }
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KalilBubble(bubble, size)
        text()
    }
}

/**
 * DS-2: the picture's silhouette in [ink], offset 1 dp in eight directions and composited once at 12 % behind the art —
 * a 1 dp outline that never darkens where the copies overlap.
 */
private fun Modifier.bubbleOutline(painter: Painter, ink: Color): Modifier = drawWithContent {
    val w = OUTLINE_WIDTH.toPx()
    val tint = ColorFilter.tint(ink, BlendMode.SrcIn)
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset.Zero, size).inflate(w), Paint().apply { alpha = OUTLINE_ALPHA })
        for (i in 0 until OUTLINE_STEPS) {
            val a = 2 * PI * i / OUTLINE_STEPS
            translate((cos(a) * w).toFloat(), (sin(a) * w).toFloat()) {
                with(painter) { draw(this@drawWithContent.size, colorFilter = tint) }
            }
        }
        canvas.restore()
    }
    drawContent()
}

private val OUTLINE_WIDTH = 1.dp
private const val OUTLINE_ALPHA = 0.12f
private const val OUTLINE_STEPS = 8
private const val LIGHT_SURFACE = 0.5f

private const val CYCLE_MILLIS = 3_000L
private const val FLOAT_FRACTION = 0.02 // ±2 % of the bubble's size
private const val GLOW_DEPTH = 0.15 // GLOW dims to 85 % at the middle of the cycle

@KalilPreviews
@Composable
private fun KalilBubblePreview() = KalilTheme {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KalilBubble(BubbleKind.WATER, BubbleSize.SMALL)
        KalilBubble(BubbleKind.CLOSED, BubbleSize.MEDIUM)
        KalilBubble(BubbleKind.WELCOME, BubbleSize.LARGE)
    }
}
