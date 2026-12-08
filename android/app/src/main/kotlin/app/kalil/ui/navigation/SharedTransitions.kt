package app.kalil.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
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
    const val AREA_MED = "area-med" // 014 T683 (FR-V50): More's „התרופה שלי“ tile → the medication place

    /** 014 T683: the suffix of a More tile's key, so a Today tile and a More tile never pair on a tab switch. */
    const val FROM_MORE = "@more"

    /** The key an area element uses: Today's tiles and an area opened from Today use [base]; More adds [FROM_MORE]. */
    fun area(base: String, fromMore: Boolean) = if (fromMore) base + FROM_MORE else base

    fun entry(id: String) = "entry-$id" // meal row → entry detail

    fun claude(id: String) = "claude-$id" // Claude card → its detail (DR-34)
}

/**
 * 014 T683: where the area elements of this part of the tree came from — true on More (its tiles) and on an area
 * screen opened from More, so the area's hero pairs with the tile he tapped ([SharedKeys.area]).
 */
val LocalAreaFromMore = staticCompositionLocalOf { false }

/**
 * Container transform with [key] (spatial.slow); a plain fade instead with reduce motion (nothing spatial moves).
 * [area] = a home or More tile ↔ its area screen's hero (014 FR-V50, ux §14): the container grows on spatial.slow
 * and the hero's content fades in from 250 ms; the key follows [LocalAreaFromMore].
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.kalilShared(key: String, area: Boolean = false): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val anim = LocalNavAnimatedScope.current ?: return this
    if (rememberReduceMotion()) return this
    val fromMore = LocalAreaFromMore.current
    return with(shared) {
        if (area) {
            this@kalilShared.sharedBounds(
                rememberSharedContentState(SharedKeys.area(key, fromMore)),
                anim,
                enter = fadeIn(tween(AREA_CONTENT_MILLIS, delayMillis = AREA_CONTENT_MILLIS)),
                exit = fadeOut(KalilMotion.Effects.fast()),
                boundsTransform = { _, _ -> KalilMotion.Spatial.slow() },
            )
        } else {
            this@kalilShared.sharedBounds(
                rememberSharedContentState(key),
                anim,
                boundsTransform = { _, _ -> KalilMotion.Spatial.slow() },
            )
        }
    }
}

/** ux §14: an area's content fades in at 250 ms, for 250 ms, while its container grows. */
const val AREA_CONTENT_MILLIS = 250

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

    /**
     * 014 T683 (FR-V50): an area screen opened from a tile — the container grows (the shared element), so the screen
     * itself only fades in after 250 ms (no fade-through scale under the growing container). From anywhere else (a
     * chart, Progress) it is the usual fade-through. Reduce motion → a fade.
     */
    fun areaEnter(reduced: Boolean, fromTile: Boolean): EnterTransition = when {
        reduced -> fadeIn(KalilMotion.Tween.fade())
        fromTile -> fadeIn(tween(AREA_CONTENT_MILLIS, delayMillis = AREA_CONTENT_MILLIS))
        else -> enter(false)
    }

    /** Back from an area to its tile screen (predictive back too): a plain fade; the container shrinks to the tile. */
    fun tileReturn(reduced: Boolean, fromArea: Boolean): EnterTransition =
        if (fromArea && !reduced) fadeIn(KalilMotion.Effects.default()) else enter(reduced)

    /** FR-V50 / ux §14: the full chart view enters from the end side (left in RTL), spatial default; reduced → fade. */
    fun AnimatedContentTransitionScope<*>.fullViewEnter(reduced: Boolean): EnterTransition = if (reduced) {
        fadeIn(KalilMotion.Tween.fade())
    } else {
        slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, KalilMotion.Spatial.default())
    }

    /** …and leaves toward the end side on back (predictive back seeks it); reduced → fade. */
    fun AnimatedContentTransitionScope<*>.fullViewPopExit(reduced: Boolean): ExitTransition = if (reduced) {
        fadeOut(KalilMotion.Tween.fade())
    } else {
        slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, KalilMotion.Spatial.default())
    }

    /** The NavHost's enter: an area opened from a tile screen grows from the tile ([areaEnter]); else fade-through. */
    fun AnimatedContentTransitionScope<NavBackStackEntry>.navEnter(reduced: Boolean): EnterTransition =
        if (isArea(targetState.destination)) {
            areaEnter(reduced, fromTile = hasTiles(initialState.destination))
        } else {
            enter(reduced)
        }

    /** The NavHost's pop enter: back from an area to a tile screen ([tileReturn]); else fade-through. */
    fun AnimatedContentTransitionScope<NavBackStackEntry>.navPopEnter(reduced: Boolean): EnterTransition =
        if (hasTiles(targetState.destination)) {
            tileReturn(reduced, fromArea = isArea(initialState.destination))
        } else {
            enter(reduced)
        }

    /**
     * BUG-144: the predictive back gesture uses these, not the pop transitions — Navigation's defaults scale the
     * screen to 70 %, also under reduce motion, and the full view shrank instead of leaving toward the end side. So
     * the gesture seeks the pop transitions: [navPopEnter], and the full view leaves toward the end side.
     */
    fun AnimatedContentTransitionScope<NavBackStackEntry>.navPredictivePopExit(reduced: Boolean): ExitTransition =
        when {
            !initialState.destination.hasRoute<ChartFullDest>() -> exit(reduced)
            reduced -> fadeOut(KalilMotion.Tween.fade())
            // A seek maps the gesture's progress onto the spec's time: a spring would be gone by halfway; linear
            // keeps the view under his finger.
            else -> slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(PREDICTIVE_MILLIS, easing = androidx.compose.animation.core.LinearEasing),
            )
        }

    private const val FADE_THROUGH_SCALE = 0.92f
    private const val PREDICTIVE_MILLIS = 300
}

/** The destinations with an area hero (a tile on Today or More opens them). */
private fun isArea(d: NavDestination?): Boolean = d != null &&
    (
        d.hasRoute<WaterDest>() ||
            d.hasRoute<WeightDest>() ||
            d.hasRoute<MovementDest>() ||
            d.hasRoute<FastingDest>() ||
            d.hasRoute<MedDest>()
    )

/** The screens with area tiles. */
private fun hasTiles(d: NavDestination?): Boolean = d != null && (d.hasRoute<TodayRoute>() || d.hasRoute<MoreRoute>())

/**
 * 014 T683 (FR-V50): an area destination's scope — its hero is a shared element with the tile he tapped: a Today tile,
 * or a More tile when the entry under this one is More ([LocalAreaFromMore]).
 */
@Composable
fun AnimatedVisibilityScope.AreaNavScope(
    navController: NavController,
    entry: NavBackStackEntry,
    content: @Composable () -> Unit,
) {
    // Read once, when the entry first shows (it is on top then: the entry under it is where he came from), and kept
    // with the entry's saved state while a screen above it shows (a full chart) and through process death.
    val fromMore = androidx.compose.runtime.saveable.rememberSaveable(entry.id) {
        navController.previousBackStackEntry?.destination?.hasRoute<MoreRoute>() == true
    }
    ProvideNavScope { CompositionLocalProvider(LocalAreaFromMore provides fromMore, content = content) }
}
