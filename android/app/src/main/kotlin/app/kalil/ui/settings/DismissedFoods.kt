package app.kalil.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.dao.LibraryFoodDao
import app.kalil.data.local.DeviceLocalStore
import app.kalil.food.FoodBank
import app.kalil.i18n.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One food he said "אל תציע" to: its id (library or bank) and the name to show. */
data class DismissedFood(val id: String, val name: String)

/** 006 T507 (A-10): Settings › מתקדם lists the dismissed foods; a tap suggests one again. */
@HiltViewModel
class DismissedFoodsViewModel
    @Inject
    constructor(
        private val local: DeviceLocalStore,
        private val dao: LibraryFoodDao,
        private val bank: FoodBank,
    ) : ViewModel() {
        private val _foods = MutableStateFlow<List<DismissedFood>>(emptyList())
        val foods: StateFlow<List<DismissedFood>> = _foods

        fun load(hebrew: Boolean) = viewModelScope.launch {
            val ids = local.dismissedFoods()
            _foods.value = ids.mapNotNull { id ->
                dao.get(id)?.takeIf { it.deletedAt == null }?.let { DismissedFood(id, it.name) }
                    ?: bank.byId(id)?.let { DismissedFood(id, it.name(hebrew)) }
            }.sortedBy { it.name }
        }

        fun restore(id: String, hebrew: Boolean) = viewModelScope.launch {
            local.setDismissed(id, false)
            load(hebrew)
        }
    }

/** Shown only while something is dismissed. */
@Composable
fun DismissedFoodsSection(viewModel: DismissedFoodsViewModel = hiltViewModel()) {
    val hebrew = AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == AppLanguage.HEBREW
    androidx.compose.runtime.LaunchedEffect(hebrew) { viewModel.load(hebrew) }
    val foods by viewModel.foods.collectAsStateWithLifecycle()
    DismissedFoodsList(foods) { viewModel.restore(it, hebrew) }
}

@Composable
fun DismissedFoodsList(foods: List<DismissedFood>, onRestore: (String) -> Unit) {
    if (foods.isEmpty()) return
    val again = stringResource(R.string.my_foods_suggest_again)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_dismissed_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.settings_dismissed_body), style = MaterialTheme.typography.bodyMedium)
        foods.forEach { f ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = again) { onRestore(f.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    f.name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Icon(Icons.Rounded.Replay, null, tint = MaterialTheme.colorScheme.primary)
                Text(again, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
