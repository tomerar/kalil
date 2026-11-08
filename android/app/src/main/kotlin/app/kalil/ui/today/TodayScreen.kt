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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.core.target.TargetCalculator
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
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
    TodayScreen(
        state = state,
        onOpenSettings = onOpenSettings,
        onCapture = { method, slot ->
            when (method) {
                CaptureMethod.WATER -> viewModel.addWater(WATER_STEP_ML)
                CaptureMethod.WEIGHT -> weightDialog = true
                else -> onCapture(method, slot)
            }
        },
        onOpenEntry = onOpenEntry,
        onAddWater = viewModel::addWater,
        onOpenWater = { waterSheet = true },
        snackbar = snackbar,
    )
    if (waterSheet) {
        WaterSheet(state, viewModel::addWater, viewModel::removeWater) { waterSheet = false }
    }
    if (weightDialog) {
        WeightDialog(initial = state.weightKg, onDismiss = { weightDialog = false }) {
            viewModel.logWeight(it)
            weightDialog = false
        }
    }
}

@Composable
private fun WeightDialog(initial: Double?, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial?.toString().orEmpty()) }
    val value = text.replace(',', '.').toDoubleOrNull()
    val valid = value != null && value in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weight_dialog_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(WEIGHT_CHARS) },
                suffix = { Text(stringResource(R.string.unit_kg)) },
                singleLine = true,
                isError = text.isNotEmpty() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(onClick = { value?.let(onSave) }, enabled = valid) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Today (ux-flows §2): items 1–4 fit the first viewport on a 6.7" phone. */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onOpenSettings: () -> Unit,
    onCapture: (CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
    onOpenEntry: (EntryUi) -> Unit = {},
    onAddWater: (Int) -> Unit = {},
    onOpenWater: () -> Unit = {},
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
                item { Hero(state) }
                item { NextAction(state.nextAction, onCapture) }
                item { Tiles(state, onAddWater, onOpenWater, onCapture) }
                items(state.meals, key = { it.slot.name }) { section -> Meal(section, onCapture, onOpenEntry) }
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
    onAddWater: (Int) -> Unit,
    onOpenWater: () -> Unit,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
) {
    val ml = stringResource(R.string.unit_ml)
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
            onAction = { onAddWater(WATER_STEP_ML) },
            onClick = onOpenWater,
        )
        MetricTile(
            Icons.Rounded.MonitorWeight,
            stringResource(R.string.capture_weight),
            state.weightKg?.let { "${formatKg(it)} ${stringResource(R.string.unit_kg)}" } ?: "—",
            KalilTheme.data.weightTrend,
            onClick = { onCapture(CaptureMethod.WEIGHT, null) },
        )
        MetricTile(
            Icons.AutoMirrored.Rounded.DirectionsRun,
            stringResource(R.string.tile_steps),
            "—",
            KalilTheme.data.movement,
            goal = null,
        )
        MetricTile(
            Icons.Rounded.FitnessCenter,
            stringResource(R.string.capture_workout),
            "—",
            KalilTheme.data.movement,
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

private const val WATER_STEP_ML = 250
private const val WEIGHT_CHARS = 6
private const val MINUTES_PER_HOUR = 60

@KalilPreviews
@Composable
private fun TodayPreview() = KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) }
