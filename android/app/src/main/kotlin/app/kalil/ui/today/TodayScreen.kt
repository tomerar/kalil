package app.kalil.ui.today

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.core.today.NextAction
import app.kalil.core.today.SlotState
import app.kalil.food.UndoEvent
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.components.BackupBanner
import app.kalil.ui.components.CaptureAction
import app.kalil.ui.components.CaptureFab
import app.kalil.ui.components.EntryRow
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.KalilRing
import app.kalil.ui.components.MealSlotSection
import app.kalil.ui.components.MealSlotState
import app.kalil.ui.components.MetricTile
import app.kalil.ui.components.NextActionCard
import app.kalil.ui.components.TripleRings
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun TodayRoute(
    onOpenSettings: () -> Unit,
    onCapture: (CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
    onOpenEntry: (EntryUi) -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
    movementViewModel: app.kalil.ui.movement.MovementViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val movement by movementViewModel.state.collectAsStateWithLifecycle()
    var workoutDialog by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    var weightDialog by remember { mutableStateOf(false) }
    val logged = stringResource(R.string.snack_logged)
    val deleted = stringResource(R.string.snack_deleted)
    val undoLabel = stringResource(R.string.action_undo)
    val waterAdded = stringResource(R.string.snack_water_added)
    val waterRemoved = stringResource(R.string.snack_water_removed)
    var waterSheet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.undo.collect { event ->
            viewModel.undoShown()
            if (event is UndoEvent.Logged) viewModel.onLogged(event.entryId) // off-schedule → check-in
            val text = when (event) {
                is UndoEvent.Logged -> logged
                is UndoEvent.Deleted -> deleted
                is UndoEvent.WaterLogged -> waterAdded
                is UndoEvent.WaterDeleted -> waterRemoved
            }
            if (snackbar.showSnackbar(text, undoLabel, duration = SnackbarDuration.Short) ==
                SnackbarResult.ActionPerformed
            ) {
                viewModel.undo(event)
            }
        }
    }
    val workoutLogged = stringResource(R.string.snack_workout_logged)
    val microLogged = stringResource(R.string.snack_micro_logged)
    LaunchedEffect(Unit) {
        movementViewModel.undo.collect { u ->
            val text = if (u is app.kalil.ui.movement.MovementUndo.Workout) workoutLogged else microLogged
            if (snackbar.showSnackbar(text, undoLabel, duration = SnackbarDuration.Short) ==
                SnackbarResult.ActionPerformed
            ) {
                movementViewModel.undo(u)
            }
        }
    }
    val checkIn by viewModel.checkIn.collectAsStateWithLifecycle()
    var snackSheet by rememberSaveable { mutableStateOf(false) }
    var snacks by remember { mutableStateOf(emptyList<app.kalil.data.entity.LibraryFoodEntity>()) }
    // Reloaded whenever the sheet is shown, including after rotation (review L2).
    LaunchedEffect(snackSheet) { if (snackSheet) snacks = viewModel.plannedSnacks() }
    var pendingCapture by remember { mutableStateOf<Pair<CaptureMethod, MealSlot?>?>(null) }
    val scope = rememberCoroutineScope()
    TodayScreen(
        state = state.copy(moveRing = movement.ring),
        movement = movement,
        onMicroDone = movementViewModel::microDone,
        onKeysPrompt = viewModel::keysPromptSeen,
        onCoachNext = { viewModel.coachNext() },
        onCoachSkip = { viewModel.coachSkip() },
        onOpenSettings = onOpenSettings,
        onCapture = { method, slot ->
            when (method) {
                CaptureMethod.WATER -> viewModel.addWater(WATER_STEP_ML)
                CaptureMethod.WEIGHT -> weightDialog = true
                CaptureMethod.SNACK -> snackSheet = true
                CaptureMethod.WORKOUT -> workoutDialog = true
                // Food inside a fast → ask first (US4 #5); never under the floor (FR-035).
                else -> scope.launch {
                    if (viewModel.shouldConfirmBreakFast()) pendingCapture = method to slot else onCapture(method, slot)
                }
            }
        },
        onOpenEntry = onOpenEntry,
        onAddWater = viewModel::addWater,
        onOpenWater = { waterSheet = true },
        onDayComplete = viewModel::setDayComplete,
        snackbar = snackbar,
    )
    checkIn?.let { CheckInSheet(onAnswer = viewModel::answerCheckIn) }
    if (snackSheet) {
        SnackSheet(
            remainingKcal = state.energy.remainingKcal,
            snacks = snacks,
            onLog = {
                viewModel.logSnack(it)
                snackSheet = false
            },
            onWater = { viewModel.addWater(WATER_STEP_ML) },
            onLogOther = {
                snackSheet = false
                onCapture(CaptureMethod.CAMERA, MealSlot.SNACK)
            },
            onDismiss = { snackSheet = false },
        )
    }
    pendingCapture?.let { (method, slot) ->
        BreakFastDialog(
            onConfirm = {
                // The fast is recorded as broken when the food is saved, not here (cancel = no change).
                pendingCapture = null
                onCapture(method, slot)
            },
            onDismiss = { pendingCapture = null },
        )
    }
    if (workoutDialog) {
        val planned = movement.summary?.plannedToday
        app.kalil.ui.movement.WorkoutDialog(
            initialType = planned?.type ?: app.kalil.core.model.WorkoutType.RUN,
            initialMinutes = planned?.minDurationMin,
            onDismiss = { workoutDialog = false },
        ) { type, min, distance, note ->
            movementViewModel.logWorkout(type, min, distance, note)
            workoutDialog = false
        }
    }
    app.kalil.ui.settings.WhatsNewOnUpdate()
    if (waterSheet) {
        WaterSheet(state, viewModel::addWater, viewModel::removeWater) { waterSheet = false }
    }
    if (weightDialog) {
        app.kalil.ui.components.WeightDialog(initial = state.weightKg, referenceKg = state.weightKg, onDismiss = {
            weightDialog =
                false
        }) {
            viewModel.logWeight(it)
            weightDialog = false
        }
    }
}

/** Today (ux-flows §2): items 1–4 fit the first viewport on a 6.7" phone. */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onOpenSettings: () -> Unit,
    movement: app.kalil.ui.movement.MovementUi = app.kalil.ui.movement.MovementUi(),
    onMicroDone: () -> Unit = {},
    onKeysPrompt: () -> Unit = {},
    onCoachNext: () -> Unit = {},
    onCoachSkip: () -> Unit = {},
    onCapture: (CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
    onOpenEntry: (EntryUi) -> Unit = {},
    onAddWater: (Int) -> Unit = {},
    onOpenWater: () -> Unit = {},
    onDayComplete: (Boolean) -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var fabExpanded by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Header(state, onOpenSettings) }
                if (state.backupBroken) item { BackupBanner(onFix = onOpenSettings) }
                if (state.syncTokenRejected) {
                    item {
                        app.kalil.ui.components.NoticeBanner(
                            stringResource(R.string.sync_token_banner),
                            stringResource(R.string.action_fix),
                            onAction = onOpenSettings,
                        )
                    }
                }
                if (state.keysPrompt) {
                    item {
                        app.kalil.ui.components.NoticeBanner(
                            stringResource(R.string.keys_prompt),
                            stringResource(R.string.keys_prompt_action),
                        ) {
                            onKeysPrompt()
                            onOpenSettings()
                        }
                    }
                }
                // A8: three tips on the first Today, each next to what it explains.
                if (state.coachMark == 0 || state.coachMark == 2) {
                    item { CoachMark(state.coachMark, onCoachNext, onCoachSkip) }
                }
                item { Hero(state) }
                if (state.fasting != app.kalil.core.habits.FastState.Off) {
                    item { FastingCard(state.fasting, state.fastLiftedToday, Modifier.padding(horizontal = 16.dp)) }
                }
                if (state.coachMark == 1) item { CoachMark(1, onCoachNext, onCoachSkip) }
                item { NextAction(state.nextAction, onCapture) }
                item { Tiles(state, movement, onAddWater, onOpenWater, onCapture, onMicroDone, onOpenSettings) }
                items(state.meals, key = { it.slot.name }) { section -> Meal(section, onCapture, onOpenEntry) }
                item { DayFooter(state.dayComplete, onDayComplete) }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
            CaptureFab(
                expanded = fabExpanded,
                onExpandedChange = { fabExpanded = it },
                onCamera = { onCapture(CaptureMethod.CAMERA, null) },
                actions = captureActions(onCapture),
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
}

@Composable
private fun captureActions(onCapture: (CaptureMethod, MealSlot?) -> Unit): List<CaptureAction> = listOf(
    CaptureAction(Icons.Rounded.Star, stringResource(R.string.capture_favorite)) {
        onCapture(CaptureMethod.FAVORITE, null)
    },
    CaptureAction(Icons.Rounded.QrCodeScanner, stringResource(R.string.capture_barcode)) {
        onCapture(CaptureMethod.BARCODE, null)
    },
    CaptureAction(Icons.Rounded.EditNote, stringResource(R.string.capture_text)) {
        onCapture(CaptureMethod.TEXT, null)
    },
    CaptureAction(Icons.Rounded.Cookie, stringResource(R.string.capture_snack)) {
        onCapture(CaptureMethod.SNACK, null)
    },
    CaptureAction(Icons.Rounded.WaterDrop, stringResource(R.string.capture_water)) {
        onCapture(CaptureMethod.WATER, null)
    },
    CaptureAction(Icons.Rounded.MonitorWeight, stringResource(R.string.capture_weight)) {
        onCapture(CaptureMethod.WEIGHT, null)
    },
    CaptureAction(Icons.Rounded.FitnessCenter, stringResource(R.string.capture_workout)) {
        onCapture(CaptureMethod.WORKOUT, null)
    },
)

@Composable
private fun Header(state: TodayUiState, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(formatDay(state.day), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        TripleRings(state.logRing, state.waterRing, state.moveRing)
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.AccountCircle, contentDescription = stringResource(R.string.cd_open_settings))
        }
    }
}

@Composable
private fun Hero(state: TodayUiState) {
    val e = state.energy
    val over = e.overKcal > 0
    val value = if (over) "+${formatNumber(e.overKcal)}" else formatNumber(e.remainingKcal)
    val caption = stringResource(if (over) R.string.today_over_caption else R.string.today_left_caption)
    val fraction = ltr("${formatNumber(e.eatenKcal)} / ${formatNumber(e.targetKcal)}")
    val consumed = stringResource(R.string.today_consumed_of, fraction)
    val cd = if (over) {
        stringResource(R.string.today_ring_cd_over, formatNumber(e.overKcal), formatNumber(e.targetKcal))
    } else {
        stringResource(R.string.today_ring_cd, formatNumber(e.remainingKcal), formatNumber(e.targetKcal))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        KalilRing(
            progress = e.progress,
            value = value,
            unit = stringResource(R.string.unit_kcal),
            caption = "$caption\n$consumed",
            contentDescription = cd,
            size = 220.dp,
        )
        val proteinText = stringResource(
            R.string.today_protein,
            ltr("${formatNumber(state.proteinG)} / ${formatNumber(state.proteinTargetG)}"),
        )
        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp).semantics(mergeDescendants = true) {
                contentDescription =
                    proteinText
            },
        ) {
            Text(proteinText, style = MaterialTheme.typography.labelLarge)
            LinearProgressIndicator(
                progress = {
                    if (state.proteinTargetG >
                        0
                    ) {
                        (state.proteinG.toFloat() / state.proteinTargetG).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                },
                color = KalilTheme.data.protein,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun NextAction(action: NextAction, onCapture: (CaptureMethod, MealSlot?) -> Unit) {
    val (text, slot) = when (action) {
        NextAction.SnapFirstMeal -> stringResource(R.string.next_snap_first) to null
        is NextAction.SnapMeal -> stringResource(R.string.next_snap_meal, stringResource(slotName(action.slot))) to
            action.slot
        is NextAction.LogMissed -> stringResource(R.string.next_log_missed, stringResource(slotName(action.slot))) to
            action.slot
        NextAction.None -> return
    }
    NextActionCard(
        text = text,
        actionLabel = stringResource(R.string.action_snap),
        onAction = { onCapture(CaptureMethod.CAMERA, slot) },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun Tiles(
    state: TodayUiState,
    movement: app.kalil.ui.movement.MovementUi,
    onAddWater: (Int) -> Unit,
    onOpenWater: () -> Unit,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onMicroDone: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val ml = stringResource(R.string.unit_ml)
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetricTile(
            Icons.Rounded.WaterDrop,
            stringResource(R.string.ring_water),
            "${formatNumber(state.waterMl)} $ml",
            KalilTheme.data.water,
            goal = "${formatNumber(state.waterGoalMl)} $ml",
            actionLabel = ltr(stringResource(R.string.water_add_250)),
            onAction = {
                haptics.perform(app.kalil.ui.haptics.KalilHaptic.SEGMENT_TICK) // every tap counts and ticks
                onAddWater(WATER_STEP_ML)
            },
            onClick = onOpenWater,
        )
        MetricTile(
            Icons.Rounded.MonitorWeight,
            stringResource(R.string.capture_weight),
            state.weightKg?.let { "${formatKg(it)} ${stringResource(R.string.unit_kg)}" } ?: "—",
            KalilTheme.data.weightTrend,
            onClick = { onCapture(CaptureMethod.WEIGHT, null) },
        )
        val sum = movement.summary
        // FR-055: planned-workout adherence this week + micro-workouts today; steps when Health Connect is on.
        MetricTile(
            Icons.Rounded.FitnessCenter,
            stringResource(R.string.tile_workouts),
            sum?.let { formatNumber(it.week.done) } ?: "—",
            KalilTheme.data.movement,
            goal = sum?.let { formatNumber(it.week.planned) },
            actionLabel = stringResource(R.string.tile_log),
            onAction = { onCapture(CaptureMethod.WORKOUT, null) },
            onClick = { onCapture(CaptureMethod.WORKOUT, null) },
        )
        if (movement.microTarget > 0) {
            MetricTile(
                Icons.Rounded.SelfImprovement,
                stringResource(R.string.tile_micro),
                formatNumber(sum?.microDone ?: 0),
                KalilTheme.data.movement,
                goal = formatNumber(movement.microTarget),
                actionLabel = ltr("+1"),
                onAction = onMicroDone,
            )
        }
        MetricTile(
            Icons.AutoMirrored.Rounded.DirectionsRun,
            stringResource(R.string.tile_steps),
            sum?.steps?.takeIf { movement.stepsOn }?.let { formatNumber(it) } ?: "—",
            KalilTheme.data.movement,
            goal = if (movement.stepsOn) formatNumber(movement.stepGoal) else null,
            actionLabel = if (movement.stepsOn) null else stringResource(R.string.tile_steps_enable),
            onAction = if (movement.stepsOn) null else onOpenSettings,
        )
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun Meal(
    section: MealSectionUi,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onOpenEntry: (EntryUi) -> Unit,
) {
    val context = LocalContext.current
    val range = if (section.startMin != null &&
        section.endMin != null
    ) {
        "${hhmm(section.startMin)}–${hhmm(section.endMin)}"
    } else {
        ""
    }
    MealSlotSection(
        title = stringResource(slotName(section.slot)),
        timeRange = range,
        kcal = section.kcal,
        state = when (section.state) {
            SlotState.LOGGED -> MealSlotState.LOGGED
            SlotState.MISSED -> MealSlotState.MISSED
            // An open window without food offers "snap" right away, like a missed one.
            SlotState.NOW -> MealSlotState.MISSED
            SlotState.UPCOMING -> MealSlotState.UPCOMING
        },
        onSnap = { onCapture(CaptureMethod.CAMERA, section.slot) },
    ) {
        section.entries.forEach { e ->
            EntryRow(
                name = e.name,
                kcal = e.kcal,
                proteinG = e.proteinG,
                carbsG = e.carbsG,
                fatG = e.fatG,
                photo = e.photoPath?.let { rememberAsyncImagePainter(File(context.filesDir, it)) },
                badge = e.badge,
                onClick = { onOpenEntry(e) },
            )
        }
    }
}

fun slotName(slot: MealSlot) = when (slot) {
    MealSlot.BREAKFAST -> R.string.slot_breakfast
    MealSlot.LUNCH -> R.string.slot_lunch
    MealSlot.DINNER -> R.string.slot_dinner
    MealSlot.SNACK -> R.string.slot_snack
    MealSlot.OTHER -> R.string.slot_other
}

private fun hhmm(min: Int) = "%02d:%02d".format(min / MINUTES_PER_HOUR, min % MINUTES_PER_HOUR)

@Composable
private fun formatDay(day: String): String {
    val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return ""
    return date.format(
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]),
    )
}

@Composable
private fun formatKg(kg: Double): String =
    NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply { maximumFractionDigits = 1 }.format(kg)

/** ux-flows §1.7: "mark day complete" — tells the weekly target update this day is fully logged (T074). */
@Composable
private fun DayFooter(complete: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = 48.dp)
                .toggleable(
                    value = complete,
                    role = androidx.compose.ui.semantics.Role.Switch,
                    onValueChange = onChange,
                ),
        ) {
            Text(
                stringResource(R.string.day_complete),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.Switch(checked = complete, onCheckedChange = null)
        }
        Text(
            stringResource(R.string.day_complete_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val WATER_STEP_ML = 250
private const val MINUTES_PER_HOUR = 60

@KalilPreviews
@Composable
private fun TodayPreview() = KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) }

@Composable
private fun CoachMark(step: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val text = when (step) {
        0 -> R.string.coach_ring
        1 -> R.string.coach_next
        else -> R.string.coach_capture
    }
    androidx.compose.material3.Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().semantics {
            liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
        },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text(
                stringResource(R.string.coach_step, formatNumber(step + 1), formatNumber(COACH_MARKS)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                stringResource(text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
            )
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                androidx.compose.material3.TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.coach_skip))
                }
                androidx.compose.material3.TextButton(onClick = onNext) {
                    Text(stringResource(if (step < COACH_MARKS - 1) R.string.coach_next_tip else R.string.coach_done))
                }
            }
        }
    }
}

private const val COACH_MARKS = app.kalil.data.settings.SettingsStore.COACH_MARKS
