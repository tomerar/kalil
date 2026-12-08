package app.kalil.ui.closeday

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.Size
import app.kalil.core.day.SizeChip
import app.kalil.core.model.MealSlot
import app.kalil.day.CloseDayData
import app.kalil.day.KnownOption
import app.kalil.day.OpenMeal
import app.kalil.day.PendingItem
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.isolate
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.rememberReduceMotion
import app.kalil.ui.today.showUndo
import app.kalil.ui.today.slotName
import app.kalil.ui.today.talkBackOn
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What the sheet's rows and footer do (the view model's actions; previews and tests pass their own). */
class CloseDayActions(
    val onKnown: (MealSlot) -> Unit = {},
    val onSize: (MealSlot, SizeChip, String) -> Unit = { _, _, _ -> },
    val onSkip: (MealSlot) -> Unit = {},
    /** FR-E05 „+“: Add food for that meal and day (the full tools). */
    val onDetails: (MealSlot) -> Unit = {},
    val onPendingSize: (PendingItem, SizeChip, String) -> Unit = { _, _, _ -> },
    val onOpenPhoto: (PendingItem) -> Unit = {},
    val onMove: (PendingItem, MealSlot) -> Unit = { _, _ -> },
    val onDelete: (PendingItem) -> Unit = {},
    val onClose: () -> Unit = {},
    val onAskFasted: () -> Unit = {},
    val onConfirmFasted: () -> Unit = {},
    val onCancelFasted: () -> Unit = {},
    val onReopen: () -> Unit = {},
)

/**
 * 008 FR-E03 (D-70): Today's footer, History (an earlier day on Today), the yesterday card and the notification open
 * this one sheet for [day]. Row actions keep the sheet open with their own Undo; closing the day dismisses it and
 * Today shows that Undo.
 */
@Composable
fun CloseDayRoute(
    day: String,
    onDismiss: () -> Unit,
    onDetails: (MealSlot, String) -> Unit,
    onOpenPhoto: (String) -> Unit,
    viewModel: CloseDayViewModel = hiltViewModel(key = "close-day"),
    /** T550: the „שלח הכל ל-Claude (N)“ row above the photos. */
    round: @Composable (CloseDayData) -> Unit = {},
    /** 009 FR-RX23: the low-intake line under the summary (module on only). */
    header: @Composable (CloseDayData) -> Unit = {},
    /** 013 A-16: the CLOSED bubble; false while the medication module is on (P13). */
    bubble: Boolean = true,
) {
    LaunchedEffect(day) { viewModel.show(day) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val undoLabel = stringResource(R.string.action_undo)
    // 014 FR-V32: once closed, the button reads „היום נסגר ✓“ until the sheet leaves.
    var done by rememberSaveable(day) { mutableStateOf(false) }
    CloseDayClosedHaptic(viewModel.closed, onClosed = { done = true }, onDismiss = onDismiss)
    LaunchedEffect(viewModel) {
        viewModel.undo.collect { u ->
            if (snackbar.showUndo(sheetUndoText(resources, u), undoLabel, talkBackOn(context))) viewModel.undo(u.event)
        }
    }
    CloseDaySheet(
        state,
        CloseDayActions(
            onKnown = viewModel::known,
            onSize = viewModel::size,
            onSkip = viewModel::skip,
            onDetails = { slot -> onDetails(slot, day) },
            onPendingSize = viewModel::pendingSize,
            onOpenPhoto = { onOpenPhoto(it.entryId) },
            onMove = viewModel::move,
            onDelete = viewModel::delete,
            onClose = viewModel::close,
            onAskFasted = viewModel::askFasted,
            onConfirmFasted = viewModel::confirmFasted,
            onCancelFasted = viewModel::cancelFasted,
            onReopen = viewModel::reopen,
        ),
        snackbar,
        onDismiss,
        round,
        header,
        bubble,
        done,
    )
}

/**
 * 014 FR-V04 / FR-V32: closing the day (complete, partial or fasted) plays CONFIRM once, the button turns into
 * „היום נסגר ✓“ ([onClosed]), and the sheet goes [CLOSE_HOLD_MILLIS] later.
 */
@Composable
internal fun CloseDayClosedHaptic(closed: Flow<Unit>, onClosed: () -> Unit = {}, onDismiss: () -> Unit) {
    val haptics = rememberKalilHaptics()
    val dismiss by rememberUpdatedState(onDismiss)
    val shown by rememberUpdatedState(onClosed)
    LaunchedEffect(closed) {
        closed.collect {
            haptics.perform(KalilHaptic.CONFIRM)
            shown()
            // The hold runs on the frame clock (an animation, not a bare delay), like every other timed thing on screen.
            Animatable(0f).animateTo(1f, tween(CLOSE_HOLD_MILLIS.toInt(), easing = LinearEasing))
            dismiss()
        }
    }
}

/** ux §11: the sheet leaves 900 ms after the day closed (the button says so meanwhile). */
const val CLOSE_HOLD_MILLIS = 900L

private fun sheetUndoText(res: android.content.res.Resources, u: SheetUndo): String {
    val meal = u.slot?.let { res.getString(slotName(it)) }.orEmpty()
    return when (u.what) {
        SheetAction.LOGGED -> u.size?.let {
            res.getString(R.string.snack_close_logged_size, meal, res.getString(sizeName(it)))
        }
            ?: res.getString(R.string.snack_close_logged, meal)
        SheetAction.SKIPPED -> res.getString(R.string.snack_close_skipped, meal)
        SheetAction.MOVED -> res.getString(R.string.snack_moved_to, meal)
        SheetAction.DELETED -> res.getString(R.string.snack_deleted)
        SheetAction.REOPENED -> res.getString(R.string.snack_day_reopened)
    }
}

fun sizeName(size: Size) = when (size) {
    Size.LIGHT -> R.string.size_light
    Size.REGULAR -> R.string.size_regular
    Size.BIG -> R.string.size_big
}

private fun sizeWord(size: Size) = when (size) {
    Size.LIGHT -> R.string.size_light_word
    Size.REGULAR -> R.string.size_regular_word
    Size.BIG -> R.string.size_big_word
}

/** FR-E03 title: today / yesterday / a date. */
@Composable
fun closeDayTitle(day: String, today: Boolean, yesterday: Boolean): String = when {
    today -> stringResource(R.string.close_day_title_today)
    yesterday -> stringResource(R.string.close_day_title_yesterday)
    else -> {
        val locale = LocalResources.current.configuration.locales[0]
        val date = runCatching { LocalDate.parse(day).format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale)) }
            .getOrDefault(day)
        stringResource(R.string.close_day_title_date, date)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloseDaySheet(
    state: CloseDayUiState,
    actions: CloseDayActions,
    snackbar: SnackbarHostState,
    onDismiss: () -> Unit,
    round: @Composable (CloseDayData) -> Unit = {},
    header: @Composable (CloseDayData) -> Unit = {},
    bubble: Boolean = true,
    done: Boolean = false,
) {
    app.kalil.ui.components.KalilSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Box {
            val d = state.data
            if (d != null) {
                CloseDayContent(d, state.confirmFasted, actions, round, header, bubble, done)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        }
    }
}

/** The sheet's body (FR-E03): the line, a row per open meal, the photos waiting, the footer. Scrolls at 200 %. */
@Composable
fun CloseDayContent(
    d: CloseDayData,
    confirmFasted: Boolean,
    actions: CloseDayActions,
    round: @Composable (CloseDayData) -> Unit = {},
    header: @Composable (CloseDayData) -> Unit = {},
    /** 013 A-16: false while the medication module can add its line (P13). */
    bubble: Boolean = true,
    /** 014 FR-V32: the day was just closed — the button reads „היום נסגר ✓“ until the sheet leaves. */
    done: Boolean = false,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val complete = d.open.isEmpty() && d.pending.isEmpty()
        // 013 A-16: CLOSED at the title's start only when everything is logged — no size chips with kcal, no photos.
        CloseDayHeader(d, complete, bubble = bubble && complete)
        header(d)
        // ux §11: the meals already answered, each with its mint ✓ (drawn one by one); no calories (FR-V32).
        LoggedMeals(d)
        d.open.forEach { meal -> OpenMealRow(meal, actions) }
        if (d.pending.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Text(
                stringResource(R.string.close_day_pending_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
            )
            round(d)
            d.pending.forEach { p -> PendingRow(p, d.windowSlots, actions) }
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        Footer(d, confirmFasted, actions, done)
    }
}

/**
 * ux §11: everything logged → „הכל רשום“ 24/800 with the CLOSED bubble (popping in; MEDIUM 72) and the sheet's own
 * title under it; otherwise the title and the missing / photos line, as 008.
 */
@Composable
private fun CloseDayHeader(d: CloseDayData, complete: Boolean, bubble: Boolean) {
    val title = closeDayTitle(d.day, d.today, d.yesterday)
    Row(
        Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (bubble) PoppingBubble()
        Column(Modifier.weight(1f)) {
            Text(
                if (complete) stringResource(R.string.close_day_all_logged) else title,
                style = if (complete) {
                    MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                } else {
                    MaterialTheme.typography.titleLarge
                },
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (complete) title else summaryLine(d),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // The sheet's own name stays a heading („לסגור את היום“), whatever the big words say.
                modifier = if (complete) Modifier.semantics { heading() } else Modifier,
            )
        }
    }
}

/** The CLOSED bubble pops in once (scale from 60 %, the spatial default spec); reduce motion → there at once. */
@Composable
private fun PoppingBubble() {
    val reduced = rememberReduceMotion()
    val scale = remember { Animatable(if (reduced) 1f else POP_FROM) }
    LaunchedEffect(Unit) { if (!reduced) scale.animateTo(1f, KalilMotion.Spatial.default()) }
    Box(
        Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
    ) {
        app.kalil.ui.components.KalilBubble(
            app.kalil.ui.components.BubbleKind.CLOSED,
            app.kalil.ui.components.BubbleSize.MEDIUM,
        )
    }
}

/** ux §11: the window's meals that are answered (logged, or „לא אכלתי“), with no photo waiting — each with a ✓. */
@Composable
private fun LoggedMeals(d: CloseDayData) {
    val open = d.open.map { it.slot }.toSet() + d.pending.map { it.slot }
    val done = d.windowSlots.filter { it !in open }
    if (done.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column {
            done.forEachIndexed { i, slot ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                val name = stringResource(slotName(slot))
                val line = if (slot in d.reading.skipped) {
                    stringResource(R.string.close_day_photo_line, name, stringResource(R.string.close_day_skipped_line))
                } else {
                    name
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        line,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    DrawnTick(i)
                }
            }
        }
    }
}

/** A mint ✓ 30 that draws its stroke [index] × 120 ms after the sheet shows (ux §11); reduce motion → drawn. */
@Composable
private fun DrawnTick(index: Int) {
    val reduced = rememberReduceMotion()
    val drawn = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            drawn.animateTo(
                1f,
                tween(TICK_DRAW_MILLIS, delayMillis = index * TICK_STEP_MILLIS, easing = FastOutSlowInEasing),
            )
        }
    }
    val circle = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    Canvas(Modifier.size(TICK)) {
        drawCircle(circle)
        val path = Path().apply {
            moveTo(size.width * TICK_A.first, size.height * TICK_A.second)
            lineTo(size.width * TICK_B.first, size.height * TICK_B.second)
            lineTo(size.width * TICK_C.first, size.height * TICK_C.second)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * drawn.value, part, true)
        drawPath(part, ink, style = Stroke(width = TICK_STROKE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun summaryLine(d: CloseDayData): String {
    val res = LocalResources.current
    val parts = buildList {
        if (d.open.isNotEmpty()) {
            add(
                res.getString(
                    R.string.close_day_missing,
                    d.open.joinToString(", ") {
                        res.getString(slotName(it.slot))
                    },
                ),
            )
        }
        if (d.pending.isNotEmpty()) {
            add(
                res.getQuantityString(R.plurals.close_day_photos, d.pending.size, d.pending.size),
            )
        }
    }
    return if (parts.isEmpty()) stringResource(R.string.close_day_all_logged) else parts.joinToString(" · ")
}

/** FR-E05: known meal · light · regular · big · „לא אכלתי“ · „+“. */
@Composable
private fun OpenMealRow(meal: OpenMeal, actions: CloseDayActions) {
    val name = stringResource(slotName(meal.slot))
    val rowCd = stringResource(R.string.close_day_row_cd, name)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics {
                heading()
                contentDescription = rowCd
            },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            meal.known?.let { k ->
                val label = when (k) {
                    is KnownOption.Yesterday -> stringResource(R.string.close_day_same_yesterday, formatNumber(k.kcal))
                    is KnownOption.Usual ->
                        stringResource(R.string.close_day_usual, isolate(k.name), formatNumber(k.kcal))
                }
                AssistChip(
                    onClick = { actions.onKnown(meal.slot) },
                    label = { Text(label) },
                    leadingIcon = { Icon(Icons.Rounded.Replay, null) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            SizeChips(meal.slot, meal.sizes) { chip, item -> actions.onSize(meal.slot, chip, item) }
            AssistChip(
                onClick = { actions.onSkip(meal.slot) },
                label = { Text(stringResource(R.string.close_day_didnt_eat)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            val details = stringResource(R.string.close_day_details_cd, name)
            IconButton(onClick = { actions.onDetails(meal.slot) }) {
                Icon(Icons.Rounded.Add, contentDescription = details)
            }
        }
    }
}

/**
 * FR-E31: „קלה · 320“ · „רגילה · 450“ · „כבדה · 640“ — the kcal always shown (P1); TalkBack „ארוחה רגילה, 450 קלוריות,
 * רשום“. [onPick] gets the chip and the estimate's item name in the app language (FR-E32).
 */
@Composable
fun SizeChips(slot: MealSlot, sizes: List<SizeChip>, onPick: (SizeChip, String) -> Unit) {
    val res = LocalResources.current
    sizes.forEach { chip ->
        val label = stringResource(sizeName(chip.size))
        val kcal = formatNumber(chip.kcal)
        val cd = stringResource(R.string.size_chip_cd, label, kcal)
        AssistChip(
            onClick = {
                onPick(
                    chip,
                    res.getString(
                        R.string.estimate_name,
                        res.getString(slotName(slot)),
                        res.getString(sizeWord(chip.size)),
                    ),
                )
            },
            label = { Text(stringResource(R.string.size_chip, label, kcal)) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
        )
    }
}

/** FR-E26: the photo (or A-14's placeholder), its meal and time, its sizes and ⋮ (open, move, delete). */
@Composable
private fun PendingRow(p: PendingItem, slots: Set<MealSlot>, actions: CloseDayActions) {
    val context = LocalContext.current
    val meal = stringResource(slotName(p.slot))
    val time = "%02d:%02d".format(p.minute / MINUTES_PER_HOUR % HOURS, p.minute % MINUTES_PER_HOUR)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val file = app.kalil.food.PhotoStore.resolve(context.filesDir, p.photoPath)
            if (file != null && !p.missing) {
                Image(
                    rememberAsyncImagePainter(file),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(THUMB).clip(CardShape),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.close_day_photo_line, meal, time),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (file == null || p.missing) PhotoMissing()
            }
            PendingMenu(p, time, slots, actions)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SizeChips(p.slot, p.sizes) { chip, item -> actions.onPendingSize(p, chip, item) }
        }
    }
}

@Composable
private fun PendingMenu(p: PendingItem, time: String, slots: Set<MealSlot>, actions: CloseDayActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.close_day_photo_more_cd, time))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.close_day_open_photo)) }, onClick = {
                open = false
                actions.onOpenPhoto(p)
            })
            (MealSlot.entries.filter { it in slots && it != p.slot }).forEach { slot ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.close_day_move_to, stringResource(slotName(slot)))) },
                    onClick = {
                        open = false
                        actions.onMove(p, slot)
                    },
                )
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.action_delete)) }, onClick = {
                open = false
                actions.onDelete(p)
            })
        }
    }
}

/** FR-E09 + A-5: close / close as partial (with its note) / „לא אכלתי היום בכלל“ (inline confirm) / reopen. */
@Composable
private fun Footer(d: CloseDayData, confirmFasted: Boolean, actions: CloseDayActions, done: Boolean = false) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (done) {
            // FR-V32: the button turns into „היום נסגר ✓“ for the moment before the sheet leaves; it does nothing.
            Button(onClick = {}, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.close_done))
            }
            return@Column
        }
        val state = d.reading.state
        if (state != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(closedText(state)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = actions.onReopen, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.close_day_reopen))
                }
            }
            return@Column
        }
        val complete = d.open.isEmpty() && d.pending.isEmpty()
        Button(onClick = actions.onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(if (complete) R.string.close_day_close else R.string.close_day_partial))
        }
        if (!complete) {
            Text(
                stringResource(R.string.close_day_partial_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!d.hasEntries) {
            if (confirmFasted) {
                Text(stringResource(R.string.close_day_fasted_confirm), style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = actions.onConfirmFasted, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.close_day_fasted_yes))
                    }
                    TextButton(onClick = actions.onCancelFasted, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            } else {
                TextButton(onClick = actions.onAskFasted, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (d.today) R.string.close_day_fasted else R.string.close_day_fasted_day))
                }
            }
        }
    }
}

fun closedText(state: DayStateKind) = when (state) {
    DayStateKind.COMPLETE -> R.string.close_day_closed
    DayStateKind.PARTIAL -> R.string.close_day_closed_partial
    DayStateKind.FASTED -> R.string.close_day_closed_fasted
}

private val THUMB = 56.dp
private val TICK = 30.dp
private val TICK_STROKE = 3.dp
private const val TICK_STEP_MILLIS = 120
private const val TICK_DRAW_MILLIS = 400
private const val POP_FROM = 0.6f
private val TICK_A = 0.28f to 0.52f
private val TICK_B = 0.44f to 0.68f
private val TICK_C = 0.73f to 0.36f
private const val MINUTES_PER_HOUR = 60
private const val HOURS = 24
