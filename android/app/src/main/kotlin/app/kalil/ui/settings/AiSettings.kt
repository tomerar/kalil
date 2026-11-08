package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.AiStatsFile
import app.kalil.ai.FatalReason
import app.kalil.ai.FoodRequest
import app.kalil.core.model.MealSlot
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.food.AnalysisService
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.components.formatNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AiTest { RUNNING, OK, BAD_KEY, NO_KEY, OFFLINE, AI_OFF }

data class AiSettingsUiState(
    val enabled: Boolean = true,
    val keySet: Boolean = false,
    val model: String = "",
    val test: AiTest? = null,
    /** R03: last 7 days of analyses (answers vs failures). */
    val week: app.kalil.core.ai.AiStats.Week = app.kalil.core.ai.AiStats.Week(0, 0),
)

/** Settings › AI (T046, FR-060): key encrypted, model editable, test connection, AI off. */
@HiltViewModel
class AiSettingsViewModel
    @Inject
    constructor(
        private val secrets: SecretStore,
        private val settings: SettingsStore,
        private val ai: AiProvider,
        private val analysis: AnalysisService,
        @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
        private val clock: app.kalil.data.repo.DayClock,
    ) : ViewModel() {
        private val test = MutableStateFlow<AiTest?>(null)

        val state: StateFlow<AiSettingsUiState> = combine(
            settings.settings,
            secrets.observeIsSet(SecretKey.GEMINI_API_KEY),
            test,
        ) { s, keySet, t ->
            val week = AiStatsFile.week(context, clock.stamp().logicalDay)
            AiSettingsUiState(s.aiEnabled, keySet, s.geminiModel, t, week)
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), AiSettingsUiState())

        fun saveKey(key: String) = viewModelScope.launch {
            if (key.isBlank()) return@launch
            secrets.set(SecretKey.GEMINI_API_KEY, key)
            analysis.retryPending() // photos waiting for a key get analysed now
            runTest()
        }

        fun removeKey() = viewModelScope.launch { secrets.clear(SecretKey.GEMINI_API_KEY) }

        fun setModel(model: String) = viewModelScope.launch {
            if (model.isBlank()) return@launch
            settings.setGeminiModel(model)
            analysis.retryPending() // a wrong model name left photos pending — try again
        }

        fun setEnabled(on: Boolean) = viewModelScope.launch {
            settings.setAiEnabled(on)
            if (on) analysis.retryPending()
        }

        fun runTest() = viewModelScope.launch {
            test.value = AiTest.RUNNING
            val r = ai.analyzeFood(
                FoodRequest(text = "1 apple", locale = "en-US", mealSlot = MealSlot.SNACK, localTime = "12:00"),
            )
            test.value = when (r) {
                is AiResult.Ok -> AiTest.OK
                is AiResult.Retryable -> AiTest.OFFLINE
                is AiResult.Fatal -> when (r.reason) {
                    FatalReason.NO_KEY -> AiTest.NO_KEY
                    FatalReason.AI_OFF -> AiTest.AI_OFF
                    FatalReason.BAD_KEY, FatalReason.BAD_REQUEST -> AiTest.BAD_KEY
                }
            }
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

@Composable
fun AiSettingsSection(viewModel: AiSettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AiSettingsContent(
        state,
        viewModel::saveKey,
        viewModel::removeKey,
        viewModel::setModel,
        viewModel::setEnabled,
        viewModel::runTest,
    )
}

@Composable
fun AiSettingsContent(
    state: AiSettingsUiState,
    onSaveKey: (String) -> Unit,
    onRemoveKey: () -> Unit,
    onModel: (String) -> Unit,
    onEnabled: (Boolean) -> Unit,
    onTest: () -> Unit,
) {
    var key by remember { mutableStateOf("") }
    var model by remember(state.model) { mutableStateOf(state.model) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_ai),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        LabeledSwitch(stringResource(R.string.ai_enabled), state.enabled, onEnabled)
        val total = state.week.ok + state.week.failed
        if (total > 0) {
            // R03: a degrading free tier shows here before it hurts (the photo queue keeps meals safe).
            Text(
                stringResource(R.string.ai_week_stats, formatNumber(total), formatNumber(state.week.failed)),
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.week.failed * FAIL_SHARE_DIVISOR > total) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Text(
            stringResource(if (state.keySet) R.string.ai_key_set else R.string.ai_key_missing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim() },
            label = { Text(stringResource(R.string.ai_key_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = model,
            onValueChange = { model = it.trim() },
            label = { Text(stringResource(R.string.ai_model_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (model != state.model) onModel(model)
                    onSaveKey(key)
                    key = ""
                },
                enabled = key.isNotBlank() || model != state.model,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_save)) }
            OutlinedButton(onClick = onTest, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ai_test))
            }
            if (state.keySet) {
                OutlinedButton(onClick = onRemoveKey, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.ai_remove_key))
                }
            }
        }
        state.test?.let { Text(stringResource(testText(it)), style = MaterialTheme.typography.bodyMedium) }
        Text(
            stringResource(R.string.ai_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun testText(t: AiTest) = when (t) {
    AiTest.RUNNING -> R.string.ai_test_running
    AiTest.OK -> R.string.ai_test_ok
    AiTest.BAD_KEY -> R.string.ai_test_bad_key
    AiTest.NO_KEY -> R.string.ai_key_missing
    AiTest.OFFLINE -> R.string.ai_test_offline
    AiTest.AI_OFF -> R.string.ai_test_off
}

/** More than a third failing → shown in the error color. */
private const val FAIL_SHARE_DIVISOR = 3
