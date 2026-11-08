package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.liveRegion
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AiTest { RUNNING, OK, BAD_KEY, NO_KEY, OFFLINE, AI_OFF, UNAVAILABLE }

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

        /** The wizard's "paste" (FR-E08): checks it's a Google key, saves it and tests it at once. */
        val pasteResult = MutableStateFlow<app.kalil.core.ai.ApiKeyFormat.Result?>(null)

        fun pasteKey(raw: String) {
            val r = app.kalil.core.ai.ApiKeyFormat.check(raw)
            pasteResult.value = r
            if (r is app.kalil.core.ai.ApiKeyFormat.Result.Ok) saveKey(r.key)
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
                    FatalReason.BAD_KEY -> AiTest.BAD_KEY
                    // Re-audit R-15: Google rejected the request, not the key (e.g. a retired model name).
                    FatalReason.BAD_REQUEST -> AiTest.UNAVAILABLE
                }
            }
            if (r is AiResult.Ok) settings.setAiProblem(null) // the Today banner (re-audit E-02) goes away
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

@Composable
fun AiSettingsSection(viewModel: AiSettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val paste by viewModel.pasteResult.collectAsStateWithLifecycle()
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_ai),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        PhotoKeyWizard(state, paste, viewModel::pasteKey, viewModel::runTest, onEnable = { viewModel.setEnabled(true) })
        AiAdvanced(state, viewModel::removeKey, viewModel::setModel, viewModel::setEnabled)
    }
}

/**
 * 003 FR-E08 (U-S-04, U-O-20): the photo key in three steps — open Google's page, paste (checked), automatic
 * test with a plain result. Used in Settings and in the optional onboarding step.
 */
@Composable
fun PhotoKeyWizard(
    state: AiSettingsUiState,
    paste: app.kalil.core.ai.ApiKeyFormat.Result?,
    onPaste: (String) -> Unit,
    onTest: () -> Unit,
    onEnable: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val working = state.keySet && state.test != AiTest.BAD_KEY && state.test != AiTest.NO_KEY
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Key saved but recognition switched off: say so and turn it on here — never "✓ on" (review H1).
        if (state.keySet && !state.enabled) {
            Text(stringResource(R.string.ai_test_off), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onEnable, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ai_turn_on))
            }
            return@Column
        }
        if (working && state.test != AiTest.RUNNING) {
            Text(
                stringResource(
                    when (state.test) {
                        AiTest.OFFLINE -> R.string.ai_test_offline
                        AiTest.UNAVAILABLE -> R.string.ai_test_unavailable
                        else -> R.string.ai_status_on
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            OutlinedButton(onClick = onTest, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ai_test))
            }
            return@Column
        }
        // Re-audit E-14: after a refused key, lead with what happened — not the "you need a key" intro.
        if (!state.keySet) Text(stringResource(R.string.ai_key_missing), style = MaterialTheme.typography.bodyMedium)
        // 1. Google's page
        Text(stringResource(R.string.ai_wiz_step1), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.ai_wiz_step1_how), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = {
                app.kalil.ui.handoff.SystemIntents.launch(context, app.kalil.ui.handoff.SystemIntents.aiKeyPage())
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.ai_wiz_open)) }
        // 2. Paste — straight from the clipboard, or into the field
        Text(stringResource(R.string.ai_wiz_step2), style = MaterialTheme.typography.titleSmall)
        Button(
            onClick = { onPaste(clipboard.getText()?.text.orEmpty()) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.ai_wiz_paste)) }
        var typed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text(stringResource(R.string.ai_key_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            isError = paste != null && paste !is app.kalil.core.ai.ApiKeyFormat.Result.Ok,
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onPaste(typed) }),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (typed.isNotBlank()) {
            OutlinedButton(onClick = { onPaste(typed) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_save))
            }
        }
        pasteText(paste)?.let {
            Text(
                stringResource(it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
            )
        }
        // 3. The automatic test's result, in plain words
        state.test?.let {
            Text(
                stringResource(testText(it)),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
            )
        }
    }
}

private fun pasteText(r: app.kalil.core.ai.ApiKeyFormat.Result?): Int? = when (r) {
    app.kalil.core.ai.ApiKeyFormat.Result.Empty -> R.string.ai_wiz_err_empty
    app.kalil.core.ai.ApiKeyFormat.Result.NotGoogle -> R.string.ai_wiz_err_not_google
    app.kalil.core.ai.ApiKeyFormat.Result.TooShort -> R.string.ai_wiz_err_short
    else -> null
}

/** Rarely needed, out of the way: on/off, model name, remove the key, this week's numbers. */
@Composable
private fun AiAdvanced(
    state: AiSettingsUiState,
    onRemoveKey: () -> Unit,
    onModel: (String) -> Unit,
    onEnabled: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.material3.TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.ai_advanced))
    }
    if (!open) return
    var model by remember(state.model) { mutableStateOf(state.model) }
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
    OutlinedTextField(
        value = model,
        onValueChange = { model = it.trim() },
        label = { Text(stringResource(R.string.ai_model_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (model != state.model) {
            Button(onClick = { onModel(model) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_save))
            }
        }
        if (state.keySet) {
            OutlinedButton(onClick = onRemoveKey, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ai_remove_key))
            }
        }
    }
    Text(
        stringResource(R.string.ai_privacy),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun testText(t: AiTest) = when (t) {
    AiTest.RUNNING -> R.string.ai_test_running
    AiTest.OK -> R.string.ai_test_ok
    AiTest.BAD_KEY -> R.string.ai_test_bad_key
    AiTest.NO_KEY -> R.string.ai_key_missing
    AiTest.OFFLINE -> R.string.ai_test_offline
    AiTest.AI_OFF -> R.string.ai_test_off
    AiTest.UNAVAILABLE -> R.string.ai_test_unavailable
}

/** More than a third failing → shown in the error color. */
private const val FAIL_SHARE_DIVISOR = 3

/** 003 US-E4 / FR-E08: is the camera path ready (a key, and recognition on)? Checked before the camera opens. */
@dagger.hilt.android.lifecycle.HiltViewModel
class PhotoReadyViewModel
    @javax.inject.Inject
    constructor(secrets: SecretStore, settings: SettingsStore) : androidx.lifecycle.ViewModel() {
        val ready: StateFlow<Boolean?> = combine(
            secrets.observeIsSet(SecretKey.GEMINI_API_KEY),
            settings.settings,
        ) { key, s -> key && s.aiEnabled }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null as Boolean?) // null = not loaded yet (review M10)

        /** Claude's data repo is set up (FR-E10: the Claude tab shows only then). */
        val claudeConnected: StateFlow<Boolean> = settings.settings.map { it.dataRepo != null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    }

/** "Photo recognition isn't on yet" — set it up (2 min) or log without a photo; never a stuck spinner (U-D-01). */
@Composable
fun PhotoSetupDialog(onSetup: () -> Unit, onWithoutPhoto: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.photo_setup_title)) },
        text = { Text(stringResource(R.string.photo_setup_body)) },
        confirmButton = {
            Button(onClick = onSetup, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.photo_setup_now))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onWithoutPhoto, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.photo_setup_without))
            }
        },
    )
}

/** Optional onboarding step "Photo food recognition — 2 minutes" (FR-E08); skippable, camera asks again later. */
@Composable
fun PhotoKeyStepRoute(onDone: () -> Unit, viewModel: AiSettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val paste by viewModel.pasteResult.collectAsStateWithLifecycle()
    androidx.compose.material3.Surface(
        Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.verticalScroll(
                androidx.compose.foundation.rememberScrollState(),
            ).padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.onb_photo_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.onb_photo_body), style = MaterialTheme.typography.bodyLarge)
            PhotoKeyWizard(state, paste, viewModel::pasteKey, viewModel::runTest, onEnable = {
                viewModel.setEnabled(true)
            })
            val ok = state.keySet && state.test == AiTest.OK
            // Re-audit R-12: the key is kept even when the check couldn't run (offline, busy) — say so and go on.
            val savedUnchecked = state.keySet && !ok && state.test != AiTest.BAD_KEY && state.test != AiTest.RUNNING
            if (ok) {
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.action_continue))
                }
            } else if (savedUnchecked) {
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.onb_photo_continue_later))
                }
            } else {
                androidx.compose.material3.TextButton(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.onb_photo_skip))
                }
            }
        }
    }
}
