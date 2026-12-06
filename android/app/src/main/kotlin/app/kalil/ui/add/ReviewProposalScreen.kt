package app.kalil.ui.add

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.roundKcal
import app.kalil.core.model.MealSlot
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.typedDecimal
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.launch

@Composable
fun ReviewProposalRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    onManual: () -> Unit,
    viewModel: ReviewProposalViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val oil = stringResource(R.string.review_oil_item)
    ReviewProposalScreen(
        state = state,
        onBack = onBack,
        onGrams = viewModel::changeGrams,
        onRemove = viewModel::remove,
        onUpdate = viewModel::update,
        onAdd = viewModel::add,
        onHiddenFat = viewModel::hiddenFat,
        onSlot = viewModel::slot,
        onManual = onManual,
        onConfirm = { viewModel.confirm(oil) },
        onFinished = onDone,
        onDelete = viewModel::delete,
        header = { state.notice?.let { ReviewNoticeLine(it) } },
        sizes = {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                app.kalil.ui.closeday.SizeChips(state.slot, state.sizes, viewModel::size)
            }
        },
    )
    // 008: a deleted photo entry closes the screen (its Undo is on Today's snackbar).
    androidx.compose.runtime.LaunchedEffect(state.done, state.phase) {
        if (state.done && state.phase == ReviewPhase.NEEDS_DETAILS) onDone()
    }
}

/** SM-F-14: Confirm wrote nothing because the meal changed (the latest is shown) or was deleted meanwhile. */
@Composable
private fun ReviewNoticeLine(notice: ReviewNotice) {
    Text(
        stringResource(if (notice == ReviewNotice.CHANGED) R.string.review_changed else R.string.review_gone),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Photo/text review (ux-flows §3): items, hidden-fat question, slot, sticky Confirm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewProposalScreen(
    state: ReviewUiState,
    onBack: () -> Unit,
    onGrams: (Int, Double) -> Unit,
    onRemove: (Int) -> Unit,
    onHiddenFat: (HiddenFat) -> Unit,
    onSlot: (MealSlot) -> Unit,
    onManual: () -> Unit,
    onConfirm: () -> Unit,
    onFinished: () -> Unit = {},
    onUpdate: (Int, NutritionItem) -> Unit = { _, _ -> },
    onAdd: (NutritionItem) -> Unit = {},
    /** 007 T529 (FR-M27): the item editor's name suggestions (null = none, the ≤ 1.2 proposals). */
    suggest: (suspend (String) -> List<app.kalil.food.Suggestion>)? = null,
    onSwap: (Int, ItemPickRef, NutritionItem) -> Unit = { _, _, _ -> },
    onUnswap: (Int) -> Unit = {},
    /** 007 review R4: a pick's source line („מקור: …“, USDA or MoH, or „מתוך: שלך“) — [app.kalil.food.FoodSuggest]. */
    sourceOf: (suspend (app.kalil.food.Suggestion) -> app.kalil.ui.components.ItemSource)? = null,
    /** 003 T351: "Meal from Claude" uses the same screen with its own title and a line about time / dropped items. */
    title: Int = R.string.review_title,
    header: @Composable () -> Unit = {},
    /** T420b: what Confirm does when it isn't a plain confirm ("Update · 540 kcal", "Keep my meal"). */
    confirmText: String? = null,
    /** 008 FR-E22: delete a photo waiting for details. */
    onDelete: () -> Unit = {},
    /** 008 FR-E36: the rough-size chips of a photo waiting for details (filled from T548). */
    sizes: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = Modifier.kalilShared(app.kalil.ui.navigation.SharedKeys.CAPTURE), // from the FAB
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        bottomBar = {
            // Floating toolbar above the keyboard (US-D4 #4): manual path · Confirm (disabled until analysis ends).
            app.kalil.ui.components.KalilFloatingToolbar {
                OutlinedButton(onClick = onManual, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.review_manual))
                }
                app.kalil.ui.components.ConfirmMorphButton(
                    text = confirmText ?: stringResource(R.string.review_confirm, formatNumber(state.totalKcal)),
                    confirmed = state.done,
                    onClick = onConfirm,
                    onFinished = onFinished,
                    enabled = state.done ||
                        (state.phase == ReviewPhase.PROPOSED && state.items.isNotEmpty() && !state.saving),
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val context = LocalContext.current
            // A-14: a photo whose file is gone (a restore without the photos) shows a placeholder, never fails.
            val photoFile = app.kalil.food.PhotoStore.resolve(context.filesDir, state.photoPath)
            val photoMissing = photoFile != null && !remember(photoFile) { photoFile.exists() }
            if (photoFile != null && !photoMissing) {
                Image(
                    rememberAsyncImagePainter(photoFile),
                    contentDescription = stringResource(R.string.review_photo_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(200.dp).padding(horizontal = 16.dp).clip(CardShape),
                )
            } else if (photoMissing) {
                app.kalil.ui.closeday.PhotoMissing(Modifier.padding(horizontal = 16.dp))
            }
            state.description?.takeIf { state.photoPath == null }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
            }
            header()
            when (state.phase) {
                ReviewPhase.LOADING -> Unit // local read, instant — never a "waiting" flash (C-11)
                // 008 FR-E22: PENDING and FAILED are one job — a photo waiting for details. No spinner.
                ReviewPhase.NEEDS_DETAILS -> Column(
                    Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.review_needs_details), style = MaterialTheme.typography.bodyLarge)
                    if (photoFile != null && !photoMissing) {
                        OutlinedButton(
                            onClick = { app.kalil.claude.ClaudeApp.sharePhoto(context, photoFile) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        ) { Text(stringResource(R.string.review_send_to_claude)) }
                    }
                    sizes()
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.action_delete)) }
                }
                ReviewPhase.PROPOSED -> {
                    // 007 F40 I1: the open editor survives a rotation (its fields are saveable too)
                    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
                    val reduced = app.kalil.ui.theme.rememberReduceMotion()
                    state.items.forEachIndexed { i, r ->
                        // Items appear as parsed, 40 ms apart (≤ 6), or at once with reduce motion.
                        val shown = remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(app.kalil.ui.theme.KalilMotion.staggerDelay(i).toLong())
                            shown.animateTo(1f, app.kalil.ui.theme.KalilMotion.Effects.default())
                        }
                        Box(Modifier.graphicsLayer { alpha = shown.value }) {
                            ItemRow(r, { g -> onGrams(i, g) }, onEdit = { editing = i }) { onRemove(i) }
                        }
                    }
                    TextButton(onClick = { editing = NEW_ITEM }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(stringResource(R.string.manual_add_item))
                    }
                    editing?.let { index ->
                        ItemEditDialog(
                            initial = state.items.getOrNull(index),
                            suggest = suggest,
                            sourceOf = sourceOf,
                            onDismiss = { editing = null },
                            onSwap = { s, item ->
                                if (index == NEW_ITEM) onAdd(item) else onSwap(index, s, item)
                                editing = null
                            },
                            onUnswap = {
                                onUnswap(index)
                                editing = null
                            },
                        ) { item ->
                            if (index == NEW_ITEM) onAdd(item) else onUpdate(index, item)
                            editing = null
                        }
                    }
                    Text(
                        stringResource(R.string.review_hidden_fat),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HiddenFat.entries.forEach { amount ->
                            FilterChip(state.hiddenFat == amount, {
                                onHiddenFat(amount)
                            }, { Text(stringResource(fatLabel(amount))) })
                        }
                    }
                    // Re-audit #4 A-15 / 007 FR-M22: the one meal picker (it wraps; never "Dinner" cut off).
                    app.kalil.ui.components.MealPicker(state.slot, onSlot)
                }
            }
        }
    }
}

@Composable
private fun ItemRow(r: ReviewItem, onGrams: (Double) -> Unit, onEdit: () -> Unit, onRemove: () -> Unit) {
    val i = r.item
    Surface(
        onClick = onEdit,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow, // confidence is shape + text, not color (US-D4 #3)
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            app.kalil.ui.components.ConfidenceBadge(r.confidence)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    i.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${formatNumber(i.kcal.roundKcal())} ${stringResource(R.string.unit_kcal)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.manual_remove_item))
                }
            }
            r.amount?.let { a ->
                Text(
                    amountText(a),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(
                    R.string.macros_short,
                    formatNumber(i.proteinG.toInt()),
                    formatNumber(i.carbsG.toInt()),
                    formatNumber(i.fatG.toInt()),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            i.grams?.let { g ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        onGrams((g * STEP_DOWN).coerceAtLeast(MIN_GRAMS))
                    }) { Icon(Icons.Rounded.Remove, stringResource(R.string.review_less)) }
                    Text(
                        "${formatNumber(g.toInt())} ${stringResource(R.string.unit_g)}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    IconButton(onClick = {
                        onGrams(g * STEP_UP)
                    }) { Icon(Icons.Rounded.Add, stringResource(R.string.review_more)) }
                }
            }
            if (r.lowConfidence) {
                Text(
                    stringResource(R.string.review_low_confidence),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** "4 יחידות", "2 פרוסות", "1.5 כפות" — Claude's count of the item (003 T351). */
@Composable
private fun amountText(a: ItemAmount): String {
    val whole = a.qty % 1.0 == 0.0
    val number = if (whole) formatNumber(a.qty.toInt()) else "%.1f".format(a.qty)
    val count = if (whole) a.qty.toInt() else OTHER_COUNT
    val plural = when (a.unit) {
        "g" -> R.plurals.amount_g
        "ml" -> R.plurals.amount_ml
        "cup" -> R.plurals.amount_cup
        "tbsp" -> R.plurals.amount_tbsp
        "slice" -> R.plurals.amount_slice
        "serving" -> R.plurals.amount_serving
        else -> R.plurals.amount_piece
    }
    return androidx.compose.ui.res.pluralStringResource(plural, count, number)
}

private const val OTHER_COUNT = 5 // a fraction reads as "other" (1.5 כפות)

private fun fatLabel(f: HiddenFat) = when (f) {
    HiddenFat.NONE -> R.string.fat_none
    HiddenFat.TEASPOON -> R.string.fat_tsp
    HiddenFat.TABLESPOON -> R.string.fat_tbsp
    HiddenFat.TWO_TABLESPOONS -> R.string.fat_two_tbsp
}

/** 007 review R4: what a pick swaps to — his row, or a bank food — kept across a rotation (saveable ids only). */
data class ItemPickRef(val libraryId: String?, val bankId: String?)

/** What the item editor holds now: the item to save (null = not valid yet) and the food it was swapped for. */
internal data class ItemDraft(val item: NutritionItem?, val picked: ItemPickRef?)

/**
 * One item in the shared item editor (007 T529, FR-M26/M27): name with suggestions, grams, kcal, macros. A pick swaps
 * the item for his food or a bank food with values for the current amount; „החזר את הערכים של Claude“ undoes it (P9).
 * Nothing is saved before Confirm (constitution).
 */
@Suppress("LongParameterList")
@Composable
internal fun ItemEditDialog(
    initial: ReviewItem?,
    suggest: (suspend (String) -> List<app.kalil.food.Suggestion>)?,
    sourceOf: (suspend (app.kalil.food.Suggestion) -> app.kalil.ui.components.ItemSource)?,
    onDismiss: () -> Unit,
    onSwap: (ItemPickRef, NutritionItem) -> Unit,
    onUnswap: () -> Unit,
    onSave: (NutritionItem) -> Unit,
) {
    var draft by remember { mutableStateOf(ItemDraft(initial?.item, null)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.manual_add_item else R.string.action_edit)) },
        text = { ItemEditFields(initial, suggest, onUnswap, sourceOf) { draft = it } },
        confirmButton = {
            TextButton(
                enabled = draft.item != null,
                onClick = {
                    val item = draft.item ?: return@TextButton
                    draft.picked?.let { onSwap(it, item) } ?: onSave(item)
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** The editor's fields — saveable (a rotation keeps what he typed, F40 I1); [onDraft] gets every change. */
@Suppress("LongMethod")
@Composable
internal fun ItemEditFields(
    initial: ReviewItem?,
    suggest: (suspend (String) -> List<app.kalil.food.Suggestion>)?,
    onUnswap: () -> Unit,
    sourceOf: (suspend (app.kalil.food.Suggestion) -> app.kalil.ui.components.ItemSource)? = null,
    onDraft: (ItemDraft) -> Unit,
) {
    fun Double?.txt() = this?.let {
        if (it % 1.0 == 0.0) it.toLong().toString() else "%.1f".format(java.util.Locale.ROOT, it)
    }.orEmpty()
    val start = initial?.item
    var name by rememberSaveable { mutableStateOf(start?.name.orEmpty()) }
    var grams by rememberSaveable { mutableStateOf(start?.grams.txt()) }
    var kcal by rememberSaveable { mutableStateOf(start?.kcal.txt()) }
    var protein by rememberSaveable { mutableStateOf(start?.proteinG.txt()) }
    var carbs by rememberSaveable { mutableStateOf(start?.carbsG.txt()) }
    var fat by rememberSaveable { mutableStateOf(start?.fatG.txt()) }
    // R4: the pick survives a rotation (ids and its source line are saveable), so the swap stays a swap
    var pickedLib by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedBank by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedSource by rememberSaveable { mutableStateOf<app.kalil.ui.components.ItemSource?>(null) }
    val picked = if (pickedLib != null || pickedBank != null) ItemPickRef(pickedLib, pickedBank) else null

    fun unpick() {
        pickedLib = null
        pickedBank = null
        pickedSource = null
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var suggestions by remember { mutableStateOf(emptyList<app.kalil.food.Suggestion>()) }
    var typedName by remember { mutableStateOf(false) }
    if (suggest != null) {
        androidx.compose.runtime.LaunchedEffect(name, typedName) {
            suggestions = if (typedName && picked == null) suggest(name) else emptyList()
        }
    }

    fun num(t: String) = typedDecimal(t).toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
    val k = num(kcal)
    val g = grams.takeIf { it.isNotBlank() }?.let(::num)
    val valid = name.isNotBlank() &&
        k != null &&
        k <= NutritionValidator.MAX_KCAL_PER_ITEM &&
        (grams.isBlank() || (g != null && g <= NutritionValidator.MAX_GRAMS_PER_ITEM))
    val item = if (valid) {
        NutritionItem(name.trim(), g, k!!, num(protein) ?: 0.0, num(carbs) ?: 0.0, num(fat) ?: 0.0, null)
    } else {
        null
    }
    androidx.compose.runtime.SideEffect { onDraft(ItemDraft(item, picked)) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        app.kalil.ui.components.ItemEditor(
            values = app.kalil.ui.components.EditorValues(name, kcal, protein, carbs, fat, grams),
            onValues = { v ->
                if (v.name != name) {
                    typedName = true
                    unpick()
                }
                name = v.name
                kcal = v.kcal
                protein = v.protein
                carbs = v.carbs
                fat = v.fat
                grams = v.grams.orEmpty()
            },
            suggestions = suggestions,
            onPick = { s ->
                ItemPick.swapItem(s.entity, num(grams) ?: start?.grams)?.let { n ->
                    pickedLib = s.entity.id.takeIf { s.mine }
                    pickedBank = s.bank?.id
                    pickedSource = provisional(s)
                    sourceOf?.let { f ->
                        scope.launch { pickedSource = runCatching { f(s) }.getOrNull() ?: provisional(s) }
                    }
                    typedName = false
                    suggestions = emptyList()
                    name = n.name
                    grams = n.grams.txt()
                    kcal = n.kcal.txt()
                    protein = n.proteinG.txt()
                    carbs = n.carbsG.txt()
                    fat = n.fatG.txt()
                }
            },
            source = pickedSource.takeIf { picked != null },
        )
        // P9: a swap is undone in the editor — Claude's values come back (before or after saving it)
        if (picked != null || initial?.orig != null) {
            TextButton(
                onClick = {
                    if (picked != null && start != null) {
                        unpick()
                        name = start.name
                        grams = start.grams.txt()
                        kcal = start.kcal.txt()
                        protein = start.proteinG.txt()
                        carbs = start.carbsG.txt()
                        fat = start.fatG.txt()
                    } else {
                        onUnswap()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.review_unswap)) }
        }
    }
}

/** R4: the source shown at once (the bank food's own: USDA or MoH), until `FoodSuggest.sourceOf` answers. */
private fun provisional(s: app.kalil.food.Suggestion): app.kalil.ui.components.ItemSource = when {
    s.bank == null -> app.kalil.ui.components.ItemSource.MINE
    s.bank.usda -> app.kalil.ui.components.ItemSource.USDA
    else -> app.kalil.ui.components.ItemSource.MOH
}

private const val NEW_ITEM = -1
private const val STEP_UP = 1.1
private const val STEP_DOWN = 0.9
private const val MIN_GRAMS = 5.0

@KalilPreviews
@Composable
private fun ReviewPreview() = KalilTheme {
    ReviewProposalScreen(ReviewSamples.proposed, {}, { _, _ -> }, {}, {}, {}, {}, {})
}
