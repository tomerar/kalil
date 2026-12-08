package app.kalil.ui.deleted

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.movement.workoutTypeName
import app.kalil.ui.components.EmptyState
import app.kalil.ui.components.byContent
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.isolate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** DR-04 "Recently deleted", from Settings › My backup and Today's menu. */
@Composable
fun RecentlyDeletedRoute(onBack: () -> Unit, viewModel: RecentlyDeletedViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val restored = stringResource(R.string.recently_deleted_restored)
    val failed = stringResource(R.string.recently_deleted_failed)
    val already = stringResource(R.string.claude_problem_already) // BUG-180: the import's own clash words
    LaunchedEffect(Unit) {
        viewModel.messages.collect {
            val text = when (it) {
                RestoreMessage.RESTORED -> restored
                RestoreMessage.FAILED -> failed
                RestoreMessage.ALREADY_ADDED -> already
            }
            snackbar.showSnackbar(text, withDismissAction = true)
        }
    }
    RecentlyDeletedScreen(state, onBack = onBack, onRestore = { viewModel.restore(it) }, snackbar = snackbar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentlyDeletedScreen(
    state: RecentlyDeletedUiState,
    onBack: () -> Unit,
    onRestore: (DeletedRow) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recently_deleted_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            state.loading -> Unit
            state.rows.isEmpty() -> EmptyState(
                title = stringResource(R.string.recently_deleted_empty_title),
                body = stringResource(R.string.recently_deleted_empty_body),
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                item {
                    Text(
                        stringResource(R.string.recently_deleted_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(state.rows, key = { it.kind.name + it.id }) { row ->
                    DeletedItem(row, onRestore = { onRestore(row) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun DeletedItem(row: DeletedRow, onRestore: () -> Unit) {
    val title = rowTitle(row)
    val restoreCd = stringResource(R.string.recently_deleted_restore_cd, title)
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge.byContent(), maxLines = 2) },
        supportingContent = { Text(stringResource(R.string.recently_deleted_day, formatDay(row.day))) },
        trailingContent = {
            Column {
                TextButton(onClick = onRestore, modifier = Modifier.semantics { contentDescription = restoreCd }) {
                    Text(stringResource(R.string.recently_deleted_restore))
                }
            }
        },
    )
}

@Composable
private fun rowTitle(row: DeletedRow): String = when (row.kind) {
    DeletedKind.FOOD -> stringResource(
        R.string.recently_deleted_food,
        row.names.joinToString(", ").ifEmpty { stringResource(R.string.recently_deleted_meal) },
        formatNumber(row.kcal ?: 0),
    )
    DeletedKind.WATER -> stringResource(
        R.string.drinks_amount, // FT-02: named by its type — "Coffee with milk · 250 ml"
        app.kalil.ui.today.drinkName(row.drink ?: app.kalil.core.food.DrinkCatalog.WATER),
        app.kalil.ui.today.mlText(row.ml ?: 0),
    )
    DeletedKind.WEIGHT -> stringResource(R.string.recently_deleted_weight, isolate((row.kg ?: 0.0).toString()))
    DeletedKind.WORKOUT -> stringResource(
        R.string.recently_deleted_workout,
        stringResource(workoutTypeName(row.workout ?: app.kalil.core.model.WorkoutType.OTHER)),
        formatNumber(row.minutes ?: 0),
    )
}

@Composable
private fun formatDay(day: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return runCatching {
        LocalDate.parse(day).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }.getOrDefault(day)
}
