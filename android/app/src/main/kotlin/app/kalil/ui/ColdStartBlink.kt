package app.kalil.ui

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.kalil.R
import kotlinx.coroutines.delay

/**
 * 013 FR-B03 (A-14, D-99): the one blink after the platform splash. The splash itself is static (ink + the adaptive
 * bubble icon, `res/values-v31/themes.xml`); the first Compose frame repeats it and the bubble blinks once:
 * frame #1 → 120 ms closed eyes → frame #1 → a 120 ms fade, 480 ms in all (≤ 500 ms).
 *
 * Only on a cold start from the launcher (`ACTION_MAIN` + `CATEGORY_LAUNCHER`, a fresh activity, once per process) —
 * never from a notification, shortcut, tile, widget, share or deep link (so never on a medication start), never in
 * onboarding (the Welcome shows WELCOME), never under reduce-motion. The overlay has no pointer input or semantics:
 * it never takes a touch and TalkBack never meets it.
 */
object ColdStartBlink {
    const val FRAME_MS = 120
    const val TOTAL_MS = 4 * FRAME_MS // frame #1, blink, frame #1, fade

    /** Test tags of the two frames (the overlay's only semantics: no text, no action, nothing TalkBack reads). */
    const val TAG_OPEN = "cold_start_blink_open"
    const val TAG_CLOSED = "cold_start_blink_closed"

    @Volatile private var claimed = false

    /** Android 12: the first version with the platform splash the blink continues. */
    const val SPLASH_API = 31

    /**
     * True only for the launcher's own intent on Android 12+ (review R-7: API 29–30 have no platform splash — there
     * the ink would be a dark flash between the light window and the app, so no ink and no blink). The caller asks
     * only for a fresh activity (no saved state), so a recreate never blinks.
     */
    fun isLauncherColdStart(
        action: String?,
        categories: Set<String>?,
        sdk: Int = android.os.Build.VERSION.SDK_INT,
    ): Boolean =
        sdk >= SPLASH_API && action == Intent.ACTION_MAIN && categories.orEmpty().contains(Intent.CATEGORY_LAUNCHER)

    /** Once per process: a second launcher start while the process lives is a warm start — no blink. */
    @Synchronized
    fun claim(): Boolean {
        if (claimed) return false
        claimed = true
        return true
    }

    /** Test seam only. */
    internal fun resetForTest() {
        claimed = false
    }

    /** Where the app opens and the reduce-motion setting decide whether the claimed blink is drawn. */
    fun shows(onboarding: Boolean, reduceMotion: Boolean): Boolean = !onboarding && !reduceMotion
}

/** Review R-7 (b): true while the cold-start blink (or the ink before it) covers the app. */
val LocalColdStartBlinking = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * Review R-7 (b): what opens its own window over the app (a dialog — What's New after an update) waits until the
 * blink is over; a dialog window would otherwise sit on top of the ink.
 */
@Composable
fun AfterColdStartBlink(content: @Composable () -> Unit) {
    if (!LocalColdStartBlinking.current) content()
}

/** The splash's own look (ink, the adaptive icon in its circle), drawn by Compose — see [ColdStartBlink]. */
@Composable
fun ColdStartBlinkOverlay(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    /** The icon's background; a test passes the public app's (unit tests run on the debug resources, DS-12). */
    background: Painter = painterResource(R.mipmap.ic_launcher_background),
) {
    var step by remember { mutableIntStateOf(0) } // 0 open, 1 closed, 2 open, 3 fading
    val done by rememberUpdatedState(onDone)
    val fade by animateFloatAsState(
        targetValue = if (step >= 3) 0f else 1f,
        animationSpec = tween(ColdStartBlink.FRAME_MS),
        label = "blink_fade",
    )
    LaunchedEffect(Unit) {
        repeat(3) {
            delay(ColdStartBlink.FRAME_MS.toLong())
            step++
        }
        delay(ColdStartBlink.FRAME_MS.toLong())
        done()
    }
    Box(
        modifier
            .fillMaxSize()
            .alpha(fade)
            .background(colorResource(R.color.kalil_splash_background))
            .clearAndSetSemantics { testTag = if (step == 1) ColdStartBlink.TAG_CLOSED else ColdStartBlink.TAG_OPEN },
        contentAlignment = Alignment.Center,
    ) {
        // The platform splash masks the 108 dp adaptive icon into a 160 dp circle: the whole canvas is 240 dp.
        Box(Modifier.size(ICON_CIRCLE).clip(CircleShape), contentAlignment = Alignment.Center) {
            Image(background, null, Modifier.requiredSize(ICON_CANVAS))
            val frame = if (step == 1) R.mipmap.ic_launcher_foreground_blink else R.mipmap.ic_launcher_foreground
            Image(
                painterResource(frame),
                null,
                Modifier.requiredSize(ICON_CANVAS),
            )
        }
    }
}

/** The ink that continues the splash while the start screen is still being read (blink candidates only). */
@Composable
fun SplashInk(modifier: Modifier = Modifier) =
    Box(modifier.fillMaxSize().background(colorResource(R.color.kalil_splash_background)))

private val ICON_CIRCLE = 160.dp
private val ICON_CANVAS = 240.dp
