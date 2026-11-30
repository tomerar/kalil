package app.kalil.ui.add

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pending?.let(::File)
        if (ok && file != null) viewModel.photoTaken(file) else file?.delete()
        pending = null
    }
    val photoScan = {
        val (uri, file) = viewModel.target()
        pending = file.path
        camera.launch(uri)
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
    )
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
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.phase) {
                BarcodePhase.READY, BarcodePhase.SCANNING -> Text(
                    stringResource(R.string.barcode_scanning),
                    style = MaterialTheme.typography.bodyLarge,
                )
                BarcodePhase.NO_BARCODE -> Message(R.string.barcode_none, onScan)
                BarcodePhase.OFFLINE -> {
                    Text(stringResource(R.string.barcode_offline))
                    OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    ProductForm(state, onEdit, onLog, unknown = true, onFinished = onFinished)
                }
                BarcodePhase.FOUND -> ProductForm(state, onEdit, onLog, unknown = false, onFinished = onFinished)
                BarcodePhase.NOT_FOUND -> {
                    // T413 (G30): a miss → "Create from the label": the My food form with the barcode only.
                    Text(stringResource(R.string.barcode_unknown, ltr(state.barcode.orEmpty())))
                    Button(
                        onClick = { state.barcode?.let(onCreateFromLabel) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.barcode_create_from_label)) }
                    OutlinedButton(onClick = onScan, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.barcode_scan_again))
                    }
                }
            }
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
            stringResource(
                R.string.error_range_grams,
                app.kalil.ui.components.formatNumber(app.kalil.core.food.NutritionValidator.MAX_GRAMS_PER_ITEM.toInt()),
            ),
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
