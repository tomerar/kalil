package app.kalil.ui.add

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.food.HiddenFat
import app.kalil.core.model.MealSlot
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.slotName
import coil3.compose.rememberAsyncImagePainter
import java.io.File

@Composable
fun ReviewProposalRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    onManual: () -> Unit,
    viewModel: ReviewProposalViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }
    val oil = stringResource(R.string.review_oil_item)
    ReviewProposalScreen(
        state = state,
        onBack = onBack,
        onGrams = viewModel::changeGrams,
        onRemove = viewModel::remove,
        onHiddenFat = viewModel::hiddenFat,
        onSlot = viewModel::slot,
        onManual = onManual,
        onConfirm = { viewModel.confirm(oil) },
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
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.review_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onManual, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.review_manual))
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = state.phase == ReviewPhase.PROPOSED && state.items.isNotEmpty(),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    ) {
                        Text(stringResource(R.string.review_confirm, formatNumber(state.totalKcal)))
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val context = LocalContext.current
            state.photoPath?.let {
                Image(
                    rememberAsyncImagePainter(File(context.filesDir, it)),
                    contentDescription = stringResource(R.string.review_photo_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(200.dp).padding(horizontal = 16.dp).clip(CardShape),
                )
            }
            state.description?.takeIf { state.photoPath == null }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
            }
            when (state.phase) {
                ReviewPhase.WAITING -> Column(
                    Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.review_waiting), style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        stringResource(R.string.review_waiting_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ReviewPhase.FAILED -> Text(
                    stringResource(R.string.review_failed),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                ReviewPhase.PROPOSED -> {
                    state.items.forEachIndexed { i, r -> ItemRow(r, { g -> onGrams(i, g) }) { onRemove(i) } }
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
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER).forEach { slot ->
                            FilterChip(state.slot == slot, { onSlot(slot) }, { Text(stringResource(slotName(slot))) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(r: ReviewItem, onGrams: (Double) -> Unit, onRemove: () -> Unit) {
    val i = r.item
    Surface(
        shape = CardShape,
        color = with(MaterialTheme.colorScheme) { if (r.lowConfidence) tertiaryContainer else surfaceContainerLow },
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    i.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${formatNumber(i.kcal.toInt())} ${stringResource(R.string.unit_kcal)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.manual_remove_item))
                }
            }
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

private fun fatLabel(f: HiddenFat) = when (f) {
    HiddenFat.NONE -> R.string.fat_none
    HiddenFat.TEASPOON -> R.string.fat_tsp
    HiddenFat.TABLESPOON -> R.string.fat_tbsp
    HiddenFat.TWO_TABLESPOONS -> R.string.fat_two_tbsp
}

private const val STEP_UP = 1.1
private const val STEP_DOWN = 0.9
private const val MIN_GRAMS = 5.0

@KalilPreviews
@Composable
private fun ReviewPreview() = KalilTheme {
    ReviewProposalScreen(ReviewSamples.proposed, {}, { _, _ -> }, {}, {}, {}, {}, {})
}
