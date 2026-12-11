package app.kalil.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.navigation.LocalNavAnimatedScope
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.navigation.kalilShared

/** How a tab captures: the day on screen (Today, Food) or today (Progress, More) — D-109, A-18. */
typealias Capture = (CaptureMethod, MealSlot?) -> Unit

/** One tab's FAB: its capture and the navigation scope the FAB → Review transform needs (FR-V11). */
@Stable
internal class FabSpec(val capture: Capture, val navScope: AnimatedVisibilityScope?)

/**
 * 014 T664 (FR-V11, D-109): each tab tells the frame how its „+“ captures; the frame draws the one FAB for the tab
 * that shows. A tab with no entry (a day ahead, a closed day, selection mode) has no FAB.
 */
@Stable
class FabSlots {
    private val specs = mutableStateMapOf<TopLevelDestination, Pair<Any, FabSpec>>()

    internal fun set(tab: TopLevelDestination, owner: Any, spec: FabSpec?) {
        if (spec == null) release(tab, owner) else specs[tab] = owner to spec
    }

    internal fun release(tab: TopLevelDestination, owner: Any) {
        if (specs[tab]?.first === owner) specs.remove(tab)
    }

    internal operator fun get(tab: TopLevelDestination): FabSpec? = specs[tab]?.second
}

/**
 * 014 T676 (FR-V23, A-22): an area screen's one primary action — a 60 dp pill at the bottom, in the area's button
 * role. On the frame it sits directly under the change bar, so the bar floats above it and the content's padding is
 * the measured stack (pill + bar + inset); alone (a test, a preview) the area draws it itself.
 */
@Stable
class AreaAction(
    val label: String,
    val roles: app.kalil.ui.theme.AreaRoles,
    /** 016 FR-MA13: a quieter pill (the area's container) when the page's main job is done. */
    val tonal: Boolean = false,
    /** 016 FR-MA45: the write landed — the pill morphs to a circle and draws a ✓ (one CONFIRM haptic). */
    val confirmed: Boolean = false,
    /** Non-null makes the pill a confirm pill; called when the ✓ is drawn. */
    val onConfirmed: (() -> Unit)? = null,
    val onClick: () -> Unit,
)

/** The frame's area-action slot: the area on screen owns it (the last one composed, released on leave). */
@Stable
class AreaActionSlot {
    private var current by mutableStateOf<Pair<Any, AreaAction>?>(null)

    internal fun set(owner: Any, action: AreaAction?) {
        if (action == null) release(owner) else current = owner to action
    }

    internal fun release(owner: Any) {
        if (current?.first === owner) current = null
    }

    internal val action: AreaAction? get() = current?.second
}

/** Whether the frame floats the change bar (over the nav, or over an area's pill — A-22). */
val LocalChangeBarFloats = staticCompositionLocalOf { false }

/** Null outside the frame: the area screen then draws its pill in its own bottom bar. */
val LocalAreaActionSlot = staticCompositionLocalOf<AreaActionSlot?> { null }

/** Registers [action] with the frame; false when there is no frame (the caller draws it). */
@Composable
fun FrameAreaAction(action: AreaAction?): Boolean {
    val slot = LocalAreaActionSlot.current ?: return false
    val owner = remember { Any() }
    SideEffect { slot.set(owner, action) }
    DisposableEffect(slot) { onDispose { slot.release(owner) } }
    return true
}

/** The 60 dp pill (FR-V23): the area's button role, full width with the 16 dp gutters. */
@Composable
fun AreaActionPill(action: AreaAction, modifier: Modifier = Modifier) {
    action.onConfirmed?.let { done ->
        ConfirmMorphButton(
            text = action.label,
            confirmed = action.confirmed,
            onClick = action.onClick,
            onFinished = done,
            modifier = modifier,
            height = AREA_PILL,
            colors = action.roles.button to action.roles.onButton,
            morphSpec = app.kalil.ui.theme.KalilMotion.Spatial.fast(),
            textStyle = MaterialTheme.typography.titleMedium,
        )
        return
    }
    androidx.compose.material3.Button(
        onClick = action.onClick,
        shape = CircleShape,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = if (action.tonal) action.roles.container else action.roles.button,
            contentColor = if (action.tonal) action.roles.onContainer else action.roles.onButton,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = AREA_PILL),
    ) { Text(action.label, style = MaterialTheme.typography.titleMedium) }
}

/** The frame's FAB slots; null outside the frame (a screen alone in a test or a preview draws no FAB). */
val LocalFabSlots = staticCompositionLocalOf<FabSlots?> { null }

/**
 * A tab's „+“: [capture] null hides it (FT3-05 a day ahead, F-D94 a closed day, selection mode). The capture is
 * read when the FAB is used, so it always has the screen's current day.
 */
@Composable
fun FrameFab(tab: TopLevelDestination, capture: Capture?) {
    val slots = LocalFabSlots.current ?: return
    val owner = remember { Any() }
    val latest by rememberUpdatedState(capture)
    val navScope = LocalNavAnimatedScope.current
    val shown = capture != null
    val spec = remember(navScope, shown) {
        if (shown) FabSpec({ method, slot -> latest?.invoke(method, slot) }, navScope) else null
    }
    SideEffect { slots.set(tab, owner, spec) }
    DisposableEffect(slots, tab) { onDispose { slots.release(tab, owner) } }
}

/**
 * 014 T664 (FR-V10, FR-V11, D-105, D-109, A-22; design-system §R "the frame"): the app's frame. On a tab: the change
 * bar floating over a row of the pill navigation and the 64 dp „+“; elsewhere the change bar alone ([selected] null:
 * no nav — the add flow, areas, Settings). The content's padding is the measured height of that bottom stack
 * (Scaffold measures it, the two-line change bar at 200 % included), so nothing scrolls under it. The frame holds the
 * shared-transition scope for the screens and the „+“ (the FAB → Review transform).
 */
@Composable
fun KalilScaffold(
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    fabSlots: FabSlots = remember { FabSlots() },
    moreUnread: Boolean = false,
    changeBar: (@Composable () -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    /** 014 FR-V13: the header bubbles' clock (the app's real one); null keeps the default (12:30). */
    bubbleClock: BubbleClock? = null,
    /** 014 T671 (FR-V40): the save moment's controller (the app's); null = no moment (a frame in a test). */
    saveMoment: SaveMomentController? = null,
    /** 014 T692 (FR-V51): the „הראה לי“ walk drawn over the whole frame (memory only, writes nothing). */
    walk: app.kalil.ui.today.WalkState = androidx.compose.runtime.saveable.rememberSaveable(
        saver = app.kalil.ui.today.WalkState.Saver,
    ) { app.kalil.ui.today.WalkState() },
    content: @Composable (PaddingValues) -> Unit,
) {
    androidx.compose.animation.SharedTransitionLayout(modifier) {
        CompositionLocalProvider(
            app.kalil.ui.navigation.LocalSharedTransitionScope provides this,
            LocalBubbleClock provides (bubbleClock ?: LocalBubbleClock.current),
            app.kalil.ui.today.LocalWalk provides walk,
            LocalSheetBubbles provides remember { SheetBubbles() },
        ) {
            if (saveMoment != null) {
                ProvideSaveMoment(saveMoment) {
                    Frame(selected, onSelect, fabSlots, moreUnread, changeBar, snackbarHost, content)
                }
            } else {
                Frame(selected, onSelect, fabSlots, moreUnread, changeBar, snackbarHost, content)
            }
        }
    }
}

@Composable
private fun Frame(
    selected: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    fabSlots: FabSlots,
    moreUnread: Boolean,
    changeBar: (@Composable () -> Unit)?,
    snackbarHost: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val areaSlot = remember { AreaActionSlot() }
    val walk = app.kalil.ui.today.LocalWalk.current
    // T692: while the walk shows it is modal — TalkBack reads only the walk (the frame comes back after it).
    val walking = walk != null && walk.step != 0
    Box {
        Scaffold(
            modifier = if (walking) Modifier.clearAndSetSemantics {} else Modifier,
            snackbarHost = snackbarHost,
            bottomBar = {
                Column {
                    // A-22: an area's pill sits right under the change bar, which floats above it (no tab is
                    // selected on an area screen).
                    val area = areaSlot.action.takeIf { selected == null }
                    val floats = selected != null || area != null
                    if (changeBar != null) {
                        Box(if (floats) Modifier.padding(horizontal = GUTTER) else Modifier) {
                            CompositionLocalProvider(LocalChangeBarFloats provides floats) { changeBar() }
                        }
                    }
                    if (area != null) {
                        AreaActionPill(
                            area,
                            Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(start = GUTTER, end = GUTTER, top = 8.dp, bottom = GUTTER),
                        )
                    }
                    if (selected != null) {
                        val stack = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(start = GUTTER, end = GUTTER, top = 8.dp, bottom = GUTTER)
                        if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
                            // BUG-133: at ≥ 150 % the pill takes the whole width (the selected name stays on one line,
                            // whole) and the „+“ sits above it, at the end side.
                            Column(
                                stack,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                FrameFabButton(fabSlots, selected)
                                NavPill(selected, onSelect, moreUnread, Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(stack, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                                NavPill(selected, onSelect, moreUnread, Modifier.weight(1f))
                                FrameFabButton(fabSlots, selected)
                            }
                        }
                    }
                }
            },
        ) { padding ->
            CompositionLocalProvider(LocalFabSlots provides fabSlots, LocalAreaActionSlot provides areaSlot) {
                content(padding)
            }
        }
        walk?.let { app.kalil.ui.today.WalkOverlay(it) }
    }
}

/** The floating pill (FR-V10): the four tabs in theme colours; the selected one sits on a `primaryContainer` pill. */
@Composable
private fun NavPill(
    selected: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
    moreUnread: Boolean,
    modifier: Modifier,
) {
    // §P: at font scale ≥ 1.5 the unselected tabs are icon-only (their names stay in semantics); never ellipsized.
    val large = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Surface(
        modifier = modifier.heightIn(min = PILL_HEIGHT)
            .then(app.kalil.ui.today.walkAnchor(app.kalil.ui.today.WalkAnchor.NAV_PILL)),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 3.dp,
    ) {
        Row(
            Modifier.heightIn(min = PILL_HEIGHT).padding(horizontal = 6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopLevelDestination.entries.forEach { top ->
                NavItem(top, top == selected, large, top == TopLevelDestination.MORE && moreUnread) { onSelect(top) }
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(
    top: TopLevelDestination,
    selected: Boolean,
    large: Boolean,
    badge: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(top.label)
    val unreadCd = stringResource(R.string.nav_more_unread_cd)
    val iconOnly = large && !selected
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (selected) colors.primaryContainer else colors.primary,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onPrimary,
        modifier = Modifier
            .then(if (selected) Modifier.weight(1f, fill = false) else Modifier)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .then(
                if (top == TopLevelDestination.FOOD) {
                    app.kalil.ui.today.walkAnchor(app.kalil.ui.today.WalkAnchor.FOOD_NAV) // T692 step 2
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {
                if (iconOnly) text = AnnotatedString(label)
                if (badge) contentDescription = unreadCd
            },
    ) {
        val icon = top.selectedIcon.takeIf { selected } ?: top.icon
        if (!large) {
            // 1.9.8 T739 (owner 2026-12-11, A-40 amends FR-V10): every tab shows its icon above its name, as in 1.9.3.
            Column(
                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .padding(horizontal = if (selected) 16.dp else 8.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Badged(badge) { Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) }
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false, // BUG-133: a name never wraps letter by letter
                )
            }
            return@Surface
        }
        Row(
            Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = if (selected) 14.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Badged(badge) { Icon(icon, contentDescription = null) }
            if (!iconOnly) {
                val text: @Composable () -> Unit = {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false, // BUG-133: a name never wraps letter by letter
                    )
                }
                text()
            }
        }
    }
}

/** Claude's unread dot (no number) on „עוד“. */
@Composable
private fun Badged(badge: Boolean, content: @Composable () -> Unit) {
    if (badge) BadgedBox(badge = { Badge() }) { content() } else content()
}

/** [tab]'s „+“ when it has one; keyed by tab, so an open „+“ sheet never carries over to another tab. */
@Composable
internal fun FrameFabButton(slots: FabSlots, tab: TopLevelDestination, modifier: Modifier = Modifier) {
    key(tab) { slots[tab]?.let { FabButton(it, modifier) } }
}

/** The 64 dp „+“ (FR-V11): tap = the „+“ sheet in the 1.9.3 order, long-press = snap in Claude (D-52, D-68). */
@Composable
private fun FabButton(spec: FabSpec, modifier: Modifier) {
    // F77 I1: a rotation keeps the „+“ sheet open.
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // 007 FR-M17 (A-22): „הדבק“'s highlight is recomputed each time the sheet opens (window focused).
    val pasteHint = LocalPasteHint.current
    val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(expanded, focused) { if (expanded && focused) pasteHint.refresh() }
    CompositionLocalProvider(LocalNavAnimatedScope provides spec.navScope) {
        KalilFabMenu(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            onPrimary = { spec.capture(CaptureMethod.CLAUDE, null) },
            items = app.kalil.ui.today.captureActions(spec.capture, pasteHint.highlighted),
            // 014 T671 (FR-V40): „+“ → ✓ after a logging save (none under reduce motion).
            confirmed = rememberSaveMoment()?.effects?.fab == true,
            modifier = modifier.kalilShared(app.kalil.ui.navigation.SharedKeys.CAPTURE), // FAB → Review
        )
    }
}

private val GUTTER = 16.dp
private val AREA_PILL = 60.dp
private val PILL_HEIGHT = 64.dp
