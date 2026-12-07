package app.kalil.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.KeyframesSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Motion tokens v2 (design-system v2 §C, FR-D02). Values equal M3 Expressive's expressive scheme, which the theme uses
 * from 014 (FR-V03). Data marks (rings, bars, lines, counts) use [value] or [countUp] — never an overshooting spec.
 * Reduce motion: spatial → [Tween.fade], numbers/rings snap (no roll); system animator scale 0 → Compose snaps
 * everything already.
 */
object KalilMotion {
    /** Spring (damping, stiffness) pairs. */
    object Spatial {
        fun <T> fast(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)

        fun <T> default(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)

        fun <T> slow(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)
    }

    object Effects {
        fun <T> fast(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)

        fun <T> default(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)

        fun <T> slow(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)
    }

    /** Rings, bars, numbers — critically damped: never overshoots (a number never shows a wrong value). */
    fun <T> value(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 380f)

    object Tween {
        private val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
        private val emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

        fun <T> check(): FiniteAnimationSpec<T> = tween(durationMillis = 160, easing = emphasizedDecelerate)

        fun <T> fade(): FiniteAnimationSpec<T> = tween(durationMillis = 150, easing = FastOutSlowInEasing)

        fun <T> reveal(): FiniteAnimationSpec<T> = tween(durationMillis = 400, easing = emphasized)

        /** Celebration particle burst (§K: ≤ 0.9 s), linear so the particles drift evenly (DR-30). */
        fun <T> burst(): FiniteAnimationSpec<T> = tween(durationMillis = BURST_MILLIS, easing = LinearEasing)
    }

    const val BURST_MILLIS = 900
    const val SHAKE_MILLIS = 300

    /** Invalid input: one short horizontal shake of [px] (DR-30: a named token, not ad-hoc keyframes). */
    @Suppress("MagicNumber") // keyframe fractions of the shake
    fun shake(px: Float): KeyframesSpec<Float> = keyframes {
        durationMillis = SHAKE_MILLIS
        px at SHAKE_MILLIS / 6
        -px at SHAKE_MILLIS / 2
        px / 2 at SHAKE_MILLIS * 5 / 6
    }

    /** First open of the day only: 40 ms between items, at most 6 staggered. */
    const val STAGGER_MILLIS = 40
    const val STAGGER_MAX = 6

    fun staggerDelay(index: Int): Int = index.coerceAtMost(STAGGER_MAX - 1).coerceAtLeast(0) * STAGGER_MILLIS

    /** 014 FR-V03: a number counting to its new value — 800 ms EaseOutCubic (never overshoots); reduced → snap. */
    fun <T> countUp(reduced: Boolean): AnimationSpec<T> =
        if (reduced) snap() else tween(durationMillis = COUNT_UP_MILLIS, easing = EaseOutCubic)

    /** 014 FR-V03: 600–900 ms. */
    const val COUNT_UP_MILLIS = 800

    /** Ring/progress fill after a log: the value spring; reduce motion → snap. */
    fun <T> ringFill(reduced: Boolean): AnimationSpec<T> = if (reduced) snap() else value()

    /** A spatial move; reduce motion → a short fade instead. */
    fun <T> spatial(reduced: Boolean): FiniteAnimationSpec<T> = if (reduced) Tween.fade() else Spatial.default()

    fun <T> fade(reduced: Boolean): AnimationSpec<T> = if (reduced) Tween.fade() else Effects.default()

    const val HIGHLIGHT_MILLIS = 2000L
}

/** The in-app "Reduce motion" setting (Settings › Appearance), provided at the app root. */
val LocalReduceMotion = compositionLocalOf { false }

/** True when the system "Remove animations" (animator scale 0) or the in-app "Reduce motion" is on. */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    val inApp = LocalReduceMotion.current
    val system = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    return inApp || system
}

/** v1 name, kept for existing call sites. */
@Composable
fun rememberReducedMotion(): Boolean = rememberReduceMotion()
