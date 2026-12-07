package app.kalil.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.rememberReduceMotion

/** 002 US-D5: shared elements between screens; absent (null) in previews, tests and reduce motion. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Gives a destination's content its navigation animation scope (needed by [kalilShared]). */
@Composable
fun AnimatedVisibilityScope.ProvideNavScope(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalNavAnimatedScope provides this, content = content)

/** Shared keys: one element travels between the two screens that use the same key. */
object SharedKeys {
    const val CAPTURE = "capture" // FAB → Review (container transform)
    const val RING = "ring" // Today ring → Progress › target
    const val WEIGHT = "weight" // weight tile → weight chart

    // 014 T667 (FR-V50): a home tile → its area screen's AreaHero.
    const val AREA_WATER = "area-water"
    const val AREA_WEIGHT = "area-weight"
    const val AREA_MOVEMENT = "area-movement"
    const val AREA_FASTING = "area-fasting"

    fun entry(id: String) = "entry-$id" // meal row → entry detail

    fun claude(id: String) = "claude-$id" // Claude card → its detail (DR-34)
}

/** Container transform with [key] (spatial.slow); a plain fade instead with reduce motion. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.kalilShared(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val anim = LocalNavAnimatedScope.current ?: return this
    if (rememberReduceMotion()) return this
    return with(shared) {
        this@kalilShared.sharedBounds(
            rememberSharedContentState(key),
            anim,
            boundsTransform = { _, _ -> KalilMotion.Spatial.slow() },
        )
    }
}

/** Fade-through for tab switches (US-D5 #2); reduce motion → 150 ms fade only. */
object KalilNavTransitions {
    fun enter(reduced: Boolean): EnterTransition = if (reduced) {
        fadeIn(KalilMotion.Tween.fade())
    } else {
        fadeIn(KalilMotion.Effects.default()) +
            scaleIn(KalilMotion.Spatial.default(), initialScale = FADE_THROUGH_SCALE)
    }

    fun exit(reduced: Boolean): ExitTransition =
        if (reduced) fadeOut(KalilMotion.Tween.fade()) else fadeOut(KalilMotion.Effects.fast())

    private const val FADE_THROUGH_SCALE = 0.92f
}
