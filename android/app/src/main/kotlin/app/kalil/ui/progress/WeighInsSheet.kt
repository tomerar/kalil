package app.kalil.ui.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.WeightRepository
import app.kalil.ui.components.WeightDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

/** A-05: past weigh-ins can be fixed or removed (P9: removed with Undo, never "are you sure?"). */
@HiltViewModel
class WeighInsViewModel
    @Inject
    constructor(
        private val weights: WeightRepository,
    ) : ViewModel() {
        val rows: StateFlow<List<WeightEntryEntity>> = weights.observeAll().map { it.reversed() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

        fun edit(row: WeightEntryEntity, kg: Double) = viewModelScope.launch {
            runCatching { weights.logForDay(row.logicalDay, kg, row.source) }
        }

        fun delete(id: String) = viewModelScope.launch { weights.deleteWeight(id) }

        fun undo(id: String) = viewModelScope.launch { weights.restoreWeight(id) }

        private companion object {
            const val STOP_MS = 5_000L
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeighInsSheet(onDismiss: () -> Unit, viewModel: WeighInsViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<WeightEntryEntity?>(null) }
    var removed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(removed) {
        if (removed != null) {
            delay(UNDO_MS)
            removed = null
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.weigh_ins_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        removed?.let { id ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.weigh_in_removed), Modifier.weight(1f))
                TextButton(onClick = {
                    viewModel.undo(id)
                    removed = null
                }) { Text(stringResource(R.string.action_undo)) }
            }
        }
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            items(rows, key = { it.id }) { row ->
                WeighInRow(row, onEdit = { editing = row }) {
                    viewModel.delete(row.id)
                    removed = row.id
                }
            }
        }
    }
    editing?.let { row ->
        WeightDialog(initial = row.kg, referenceKg = null, onDismiss = { editing = null }) {
            viewModel.edit(row, it)
            editing = null
        }
    }
}

@Composable
private fun WeighInRow(row: WeightEntryEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    val day = LocalDate.parse(row.logicalDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    val editLabel = stringResource(R.string.weigh_in_edit, day)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClickLabel = editLabel, onClick = onEdit)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(day, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.weigh_in_kg, "%.1f".format(row.kg)), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.weigh_in_delete, day))
        }
    }
}

private const val UNDO_MS = 6_000L
