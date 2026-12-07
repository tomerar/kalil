package app.kalil.ui.add

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.ltr
import app.kalil.ui.components.shakeOn
import app.kalil.ui.theme.KalilTheme
import java.io.File

@Composable
fun BarcodeRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    onCreateFromLabel: (String) -> Unit = {},
    viewModel: BarcodeViewModel = hiltViewModel(),
    /** 007 FR-M25 / A-2: manual entry with this barcode carried (saved with the food). */
    onManual: (String) -> Unit = {},
    /** 007 FR-M25 / A-2: Snap the label in Claude (the barcode is not kept). */
    onSnapLabel: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pending?.let(::File)
        if (ok && file != null) {
            viewModel.photoTaken(file)
        } else {
            file?.delete()
            viewModel.cameraUnavailable() // F1-64: refused or cancelled — never a silent „Reading…“
        }
        pending = null
    }
    val photoScan = {
        launchPhotoScan(viewModel::target, camera::launch, { pending = it }, viewModel::cameraUnavailable)
    }
    // 003 U-D-16: a live scanner — point at the code, done. No Play services module → the photo way, as before.
    val context = androidx.compose.ui.platform.LocalContext.current
    val scan: () -> Unit = {
        runCatching {
            LiveBarcode.client(context).startScan()
                .addOnSuccessListener { viewModel.codeScanned(it.rawValue) }
                // His choice: the first scan's cancel leaves the flow; a re-scan's cancel keeps the screen he was on.
                .addOnCanceledListener { if (state.phase == BarcodePhase.READY) onBack() }
                .addOnFailureListener { photoScan() }
        }.onFailure { photoScan() }
    }
    LaunchedEffect(Unit) { if (state.phase == BarcodePhase.READY) scan() }
    BarcodeScreen(
        state,
        onBack,
        onScan = scan,
        onEdit = viewModel::edit,
        onRetry = viewModel::retry,
        onLog = viewModel::log,
        onFinished = onDone,
        onCreateFromLabel = onCreateFromLabel,
        onManual = onManual,
        onSnapLabel = onSnapLabel,
    )
}

/**
 * F1-64 (BUG-098, D191-08): the photo way — a camera that can't open (no camera app, a refused permission) never
 * crashes: the temp file goes and [unavailable] tells him.
 */
internal fun launchPhotoScan(
    target: () -> Pair<android.net.Uri, File>,
    launch: (android.net.Uri) -> Unit,
    pending: (String?) -> Unit,
    unavailable: () -> Unit,
) {
    var made: File? = null
    runCatching {
        val (uri, file) = target()
        made = file
        pending(file.path)
        launch(uri)
    }.onFailure {
        made?.delete()
        pending(null)
        unavailable()
    }
}

/** Barcode (T045): photo → ML Kit → library / Open Food Facts → amount → log; unknown → manual add. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScreen(
    state: BarcodeUiState,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onEdit: (BarcodeUiState.() -> BarcodeUiState) -> Unit,
    onRetry: () -> Unit,
    onLog: () -> Unit,
    onFinished: () -> Unit = {},
    onCreateFromLabel: (String) -> Unit = {},
    onManual: (String) -> Unit = {},
    onSnapLabel: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.capture_barcode)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.phase) {
                BarcodePhase.CAMERA_OFF -> Message(R.string.barcode_camera_off, onScan)
                BarcodePhase.READY, BarcodePhase.SCANNING -> Text(
                    stringResource(R.string.barcode_scanning),
                    style = MaterialTheme.typography.bodyLarge,
                )
                BarcodePhase.NO_BARCODE -> Message(R.string.barcode_none, onScan)
                BarcodePhase.OFFLINE -> {
                    // A-3: offline keeps the 1.5.0 form below; „נסה שוב“ and the three ways are above it.
                    Text(stringResource(R.string.barcode_offline))
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("barcode-retry"),
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                    MissActions(state, onCreateFromLabel, onManual, onSnapLabel)
                    ProductForm(state, onEdit, onLog, unknown = true, onFinished = onFinished)
                }
                BarcodePhase.FOUND -> {
                    // FR-M24: where the values come from — his product, or Open Food Facts
                    Text(
                        stringResource(
                            if (state.fromOff) R.string.barcode_source_off else R.string.barcode_source_mine,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("barcode-source"),
                    )
                    ProductForm(state, onEdit, onLog, unknown = false, onFinished = onFinished)
                }
                BarcodePhase.NOT_FOUND -> {
                    // T413 (G30) + 007 FR-M25: a miss offers three ways — the label form, manual entry, Claude.
                    Text(stringResource(R.string.barcode_unknown, ltr(state.barcode.orEmpty())))
                    MissActions(state, onCreateFromLabel, onManual, onSnapLabel)
                    OutlinedButton(onClick = onScan, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.barcode_scan_again))
                    }
                }
            }
        }
    }
}

/** 007 FR-M25 (A-2): „צור מהתווית“, „הזנה ידנית“ (the barcode is carried) and „צלם את התווית ב-Claude“ (it is not). */
@Composable
private fun MissActions(
    state: BarcodeUiState,
    onCreateFromLabel: (String) -> Unit,
    onManual: (String) -> Unit,
    onSnapLabel: () -> Unit,
) {
    val code = state.barcode ?: return
    Button(
        onClick = { onCreateFromLabel(code) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("barcode-label"),
    ) { Text(stringResource(R.string.barcode_create_from_label)) }
    OutlinedButton(
        onClick = { onManual(code) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("barcode-manual"),
    ) { Text(stringResource(R.string.capture_manual)) }
    OutlinedButton(
        onClick = onSnapLabel,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("barcode-claude"),
    ) {
        Column {
            Text(stringResource(R.string.barcode_snap_label))
            Text(
                stringResource(R.string.barcode_snap_label_note),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun Message(text: Int, onScan: () -> Unit) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    Button(onClick = onScan, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Rounded.QrCodeScanner, null)
        Text(stringResource(R.string.barcode_scan_again), modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun ProductForm(
    state: BarcodeUiState,
    onEdit: (BarcodeUiState.() -> BarcodeUiState) -> Unit,
    onLog: () -> Unit,
    unknown: Boolean,
    onFinished: () -> Unit = {},
) {
    if (unknown) {
        Field(state.name, R.string.manual_name, null, text = true) { v -> onEdit { copy(name = v) } }
        Text(stringResource(R.string.barcode_per_100), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(state.kcal100, R.string.manual_kcal, R.string.unit_kcal, Modifier.weight(1f)) { v ->
                onEdit { copy(kcal100 = v) }
            }
            Field(state.protein100, R.string.manual_protein, R.string.unit_g, Modifier.weight(1f)) { v ->
                onEdit { copy(protein100 = v) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(state.carbs100, R.string.manual_carbs, R.string.unit_g, Modifier.weight(1f)) { v ->
                onEdit { copy(carbs100 = v) }
            }
            Field(state.fat100, R.string.manual_fat, R.string.unit_g, Modifier.weight(1f)) { v ->
                onEdit { copy(fat100 = v) }
            }
        }
    } else {
        Text(state.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.barcode_found_per_100, ltr(state.kcal100)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(stringResource(R.string.barcode_amount), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.servingGrams?.let { g ->
            FilterChip(state.grams == g.toInt().toString(), {
                onEdit { copy(grams = g.toInt().toString()) }
            }, { Text(stringResource(R.string.barcode_serving, g.toInt())) })
        }
        FilterChip(state.grams == "100", {
            onEdit { copy(grams = "100") }
        }, { Text(stringResource(R.string.barcode_100g)) })
    }
    Field(state.grams, R.string.manual_grams, R.string.unit_g) { v -> onEdit { copy(grams = v) } }
    // T407 (L5): the meal it goes to — by the time unless he picks one (a meal card's "+" pre-picks it).
    Text(stringResource(R.string.edit_meal), style = MaterialTheme.typography.titleMedium)
    // FR-M23: chosen before (Add food, a meal "+") = „לארוחת X ▾“; opened from the "+" sheet = the full picker.
    if (state.slotGiven) {
        app.kalil.ui.components.MealPickerCompact(state.slot, { s -> onEdit { copy(slot = s) } })
    } else {
        app.kalil.ui.components.MealPicker(state.slot, { s -> onEdit { copy(slot = s) } })
    }
    if (state.invalid) {
        Text(
            if (state.overCap) {
                stringResource(
                    R.string.error_item_kcal,
                    app.kalil.ui.components.formatNumber(
                        app.kalil.core.food.NutritionValidator.MAX_KCAL_PER_ITEM.toInt(),
                    ),
                )
            } else {
                stringResource(
                    R.string.error_range_grams,
                    app.kalil.ui.components.formatNumber(
                        app.kalil.core.food.NutritionValidator.MAX_GRAMS_PER_ITEM.toInt(),
                    ),
                )
            },
            color = MaterialTheme.colorScheme.error,
        )
    }
    app.kalil.ui.components.RejectOnInvalid(state.invalid)
    app.kalil.ui.components.ConfirmMorphButton(
        text = stringResource(R.string.barcode_log),
        confirmed = state.done,
        onClick = onLog,
        onFinished = onFinished,
        modifier = Modifier.shakeOn(state.invalid),
    )
}

@Composable
private fun Field(
    value: String,
    label: Int,
    unit: Int?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    text: Boolean = false,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v ->
            onChange(
                if (text) {
                    v.take(MAX_NAME)
                } else {
                    v.filter {
                        it.isDigit() ||
                            it == '.' ||
                            it == ','
                    }.take(MAX_NUM)
                },
            )
        },
        label = { Text(stringResource(label), maxLines = 1) },
        suffix = unit?.let { { Text(stringResource(it)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (text) KeyboardType.Text else KeyboardType.Decimal),
        modifier = modifier,
    )
}

private const val MAX_NAME = 80
private const val MAX_NUM = 7

@KalilPreviews
@Composable
private fun BarcodePreview() = KalilTheme {
    BarcodeScreen(
        BarcodeUiState(
            phase = BarcodePhase.FOUND,
            barcode = "7290000066318",
            name = "Cottage cheese 5%",
            kcal100 = "95",
            servingGrams = 50.0,
            grams = "50",
        ),
        {},
        {},
        {},
        {},
        {},
    )
}

/** Google's code scanner (ML Kit underneath): food barcodes only, its own full-screen camera UI. */
private object LiveBarcode {
    fun client(context: android.content.Context) = com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(
        context,
        com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_13,
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_8,
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_A,
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_E,
            )
            .enableAutoZoom()
            .build(),
    )
}
