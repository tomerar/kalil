package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.Alignment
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
import app.kalil.ui.components.ltr
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The settings test's outcome — one per failure kind (003 T333, gemini-review G1/G6). */
enum class AiTest {
    RUNNING,
    OK,
    NO_KEY,
    AI_OFF,
    BAD_KEY,
    TIMEOUT,
    NO_NETWORK,
    QUOTA_TODAY,
    RATE_LIMIT,
    SERVER,
    NOT_IN_FREE_TIER,
    MODEL_NOT_FOUND,
    BAD_REQUEST,
}

data class AiSettingsUiState(
    val enabled: Boolean = true,
    val keySet: Boolean = false,
    val model: String = "",
    val test: AiTest? = null,
    /** Seconds since the test started (while running) or how long it took (G6). */
    val testSeconds: Int = 0,
    /** "QUOTA_TODAY · HTTP 429 · RESOURCE_EXHAUSTED" — the "פרטים" line (G9); null when it worked. */
    val testDetails: String? = null,
    /** A fallback model took over during the test (G7): "משתמש ב-…". */
    val switchedTo: String? = null,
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
        private val diagnostics: app.kalil.ai.AiDiagnostics,
    ) : ViewModel() {
        private data class TestRun(
            val result: AiTest? = null,
            val seconds: Int = 0,
            val details: String? = null,
            val switchedTo: String? = null,
        )

        private val test = MutableStateFlow(TestRun())

        val state: StateFlow<AiSettingsUiState> = combine(
            settings.settings,
            secrets.observeIsSet(SecretKey.GEMINI_API_KEY),
            test,
        ) { s, keySet, t ->
            val week = AiStatsFile.week(context, clock.stamp().logicalDay)
            AiSettingsUiState(s.aiEnabled, keySet, s.geminiModel, t.result, t.seconds, t.details, t.switchedTo, week)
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

        private var running: kotlinx.coroutines.Job? = null

        /** Models the key can use (G7: the Advanced picker); null until loaded. */
        val models = MutableStateFlow<List<String>?>(null)

        private var loading: kotlinx.coroutines.Job? = null

        fun loadModels() {
            if (loading?.isActive == true) return
            loading = viewModelScope.launch { models.value = (ai.listModels() as? AiResult.Ok)?.value.orEmpty() }
        }

        /** Review M3: the last AI calls as plain text (redacted, no key) — he pastes it to us. */
        fun diagnosticsText(): String = diagnostics.exportText()

        /**
         * 003 T333 (G6): one run at a time, at most [TEST_TIMEOUT_MS], seconds shown while it runs, and a result
         * named by kind with the "פרטים" line. A fallback model that took over is said ("משתמש ב-…").
         */
        fun runTest() {
            if (running?.isActive == true) return
            running = viewModelScope.launch {
                val before = settings.current().geminiModel
                val started = System.currentTimeMillis()

                fun seconds() = ((System.currentTimeMillis() - started) / MS_PER_SECOND).toInt()
                test.value = TestRun(AiTest.RUNNING)
                val ticker = launch {
                    while (true) {
                        kotlinx.coroutines.delay(MS_PER_SECOND)
                        test.value = TestRun(AiTest.RUNNING, seconds())
                    }
                }
                // Review M1: the provider's own 25 s budget ends first, so its classified result (and the
                // diagnostics entry) arrive; this outer limit only guards against a stuck call.
                val r = kotlinx.coroutines.withTimeoutOrNull(TEST_TIMEOUT_MS + OUTER_MARGIN_MS) {
                    ai.analyzeFood(
                        FoodRequest(
                            text = "1 apple",
                            locale = "en-US",
                            mealSlot = MealSlot.SNACK,
                            localTime = "12:00",
                            timeoutMs = TEST_TIMEOUT_MS,
                            fasterOnTimeout = true, // T341
                        ),
                    )
                }
                ticker.cancel()
                val after = settings.current().geminiModel
                val failure = when (r) {
                    is AiResult.Retryable -> r.failure
                    is AiResult.Fatal -> r.failure
                    else -> null
                }
                test.value = TestRun(
                    result = testResult(r),
                    seconds = seconds(),
                    details = when {
                        r == null -> app.kalil.core.ai.AiFailureKind.TIMEOUT.name
                        r is AiResult.Ok -> (r.value as? app.kalil.ai.FoodAnalysis.Invalid)?.let {
                            "ANSWER · ${it.reason}"
                        }
                        else -> failure?.details()
                    },
                    switchedTo = after.takeIf { it != before },
                )
                if (r is AiResult.Ok) settings.setAiProblem(null) // the Today banner (re-audit E-02) goes away
            }
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
            const val TEST_TIMEOUT_MS = 25_000L
            private const val OUTER_MARGIN_MS = 5_000L
            private const val MS_PER_SECOND = 1_000L
        }
    }

/** A test answer → what the owner reads (one result per kind; never "no internet" for a quota). */
internal fun testResult(r: AiResult<*>?): AiTest = when (r) {
    null -> AiTest.TIMEOUT
    // Review M4: an answer that couldn't be read (cut off, blocked) is not "works".
    is AiResult.Ok -> if (r.value is app.kalil.ai.FoodAnalysis.Invalid) AiTest.BAD_REQUEST else AiTest.OK
    is AiResult.Retryable -> retryResult(r.failure?.kind)
    is AiResult.Fatal -> fatalResult(r.reason)
}

private fun retryResult(kind: app.kalil.core.ai.AiFailureKind?): AiTest = when (kind) {
    app.kalil.core.ai.AiFailureKind.TIMEOUT -> AiTest.TIMEOUT
    app.kalil.core.ai.AiFailureKind.QUOTA_TODAY -> AiTest.QUOTA_TODAY
    app.kalil.core.ai.AiFailureKind.RATE_LIMIT -> AiTest.RATE_LIMIT
    app.kalil.core.ai.AiFailureKind.SERVER -> AiTest.SERVER
    else -> AiTest.NO_NETWORK
}

private fun fatalResult(reason: FatalReason): AiTest = when (reason) {
    FatalReason.NO_KEY -> AiTest.NO_KEY
    FatalReason.AI_OFF -> AiTest.AI_OFF
    FatalReason.BAD_KEY -> AiTest.BAD_KEY
    FatalReason.NOT_IN_FREE_TIER -> AiTest.NOT_IN_FREE_TIER
    FatalReason.MODEL_NOT_FOUND -> AiTest.MODEL_NOT_FOUND
    // Re-audit R-15: Google rejected the request, not the key.
    FatalReason.BAD_REQUEST -> AiTest.BAD_REQUEST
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
        PhotoKeyWizard(
            state,
            paste,
            viewModel::pasteKey,
            viewModel::runTest,
            onEnable = { viewModel.setEnabled(true) },
            diagnostics = viewModel::diagnosticsText,
        )
        val models by viewModel.models.collectAsStateWithLifecycle()
        AiAdvanced(
            state,
            viewModel::removeKey,
            viewModel::setModel,
            viewModel::setEnabled,
            models = models,
            onLoadModels = { viewModel.loadModels() },
        )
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
    diagnostics: (() -> String)? = null,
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
        if (working) {
            if (state.test ==
                null
            ) {
                Text(stringResource(R.string.ai_status_on), style = MaterialTheme.typography.bodyLarge)
            }
            TestResult(state, onTest, diagnostics = diagnostics)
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
        if (state.test != null) TestResult(state, onTest, showButton = false, diagnostics = diagnostics)
    }
}

/**
 * The test's result (003 T333): "בודק… 7 שנ׳" while it runs (the button waits), then what happened in plain
 * words with its fix, and a small "פרטים" line (kind · HTTP · Google status · seconds — never the key).
 */
@Composable
fun TestResult(
    state: AiSettingsUiState,
    onTest: () -> Unit,
    showButton: Boolean = true,
    /** Review M3: the last AI calls to the clipboard (redacted), so he can send them; null hides the button. */
    diagnostics: (() -> String)? = null,
) {
    val test = state.test
    if (test != null) {
        Text(
            when {
                test == AiTest.RUNNING -> stringResource(R.string.ai_test_running_s, state.testSeconds)
                test == AiTest.OK && state.switchedTo != null -> stringResource(
                    R.string.ai_test_switched,
                    state.switchedTo,
                )
                // Settings: the steady state ("✓ … is on"); the wizard's step 3 says "works, snap a meal".
                test == AiTest.OK -> stringResource(if (showButton) R.string.ai_status_on else R.string.ai_test_ok)
                test == AiTest.NOT_IN_FREE_TIER || test == AiTest.MODEL_NOT_FOUND ->
                    stringResource(testText(test), state.model)
                else -> stringResource(testText(test))
            },
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
        )
        state.testDetails?.takeIf { test != AiTest.RUNNING }?.let {
            Text(
                stringResource(R.string.ai_test_details, it, state.testSeconds),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (diagnostics != null) {
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                var copied by remember { mutableStateOf(false) }
                androidx.compose.material3.TextButton(
                    onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(diagnostics()))
                        copied = true
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(if (copied) R.string.ai_details_copied else R.string.ai_details_copy)) }
            }
        }
    }
    if (showButton || test != AiTest.OK) {
        OutlinedButton(
            onClick = onTest,
            enabled = test != AiTest.RUNNING, // G6: one test at a time
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            val again = test != null && test != AiTest.OK && test != AiTest.RUNNING
            Text(stringResource(if (again) R.string.ai_test_again else R.string.ai_test))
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
    /** G7: the models Google offers this key (null = not loaded yet). */
    models: List<String>? = null,
    onLoadModels: () -> Unit = {},
) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.material3.TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.ai_advanced))
    }
    if (!open) return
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
    // G7: a picker from Google's list (generateContent Flash models), not free text.
    Text(stringResource(R.string.ai_model_current, state.model), style = MaterialTheme.typography.bodyMedium)
    when {
        !state.keySet -> Unit
        models == null -> OutlinedButton(onClick = onLoadModels, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.ai_model_choose))
        }
        models.isEmpty() -> Column {
            Text(
                stringResource(R.string.ai_model_list_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onLoadModels, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ai_test_again))
            }
        }
        else -> Column(Modifier.selectableGroup()) {
            models.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected = m == state.model,
                        role = androidx.compose.ui.semantics.Role.RadioButton,
                        onClick = { onModel(m) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.RadioButton(selected = m == state.model, onClick = null)
                    Text(ltr(m), modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    AiTest.AI_OFF -> R.string.ai_test_off
    AiTest.TIMEOUT -> R.string.ai_test_timeout
    AiTest.NO_NETWORK -> R.string.ai_test_offline
    AiTest.QUOTA_TODAY -> R.string.ai_test_quota_today
    AiTest.RATE_LIMIT -> R.string.ai_test_rate_limit
    AiTest.SERVER -> R.string.ai_test_server
    AiTest.NOT_IN_FREE_TIER -> R.string.ai_test_not_free
    AiTest.MODEL_NOT_FOUND -> R.string.ai_test_model_gone
    AiTest.BAD_REQUEST -> R.string.ai_test_unavailable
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
            PhotoKeyWizard(
                state,
                paste,
                viewModel::pasteKey,
                viewModel::runTest,
                onEnable = { viewModel.setEnabled(true) },
                diagnostics = viewModel::diagnosticsText,
            )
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
