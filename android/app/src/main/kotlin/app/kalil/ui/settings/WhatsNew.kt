package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.BuildConfig
import app.kalil.R
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.release.WhatsNew
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.components.ltr
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** T093: "What's new" once after an update (shown on Today), always reachable from Settings › About. */
@HiltViewModel
class WhatsNewViewModel
    @Inject
    constructor(
        private val settings: SettingsStore,
        @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
        module: app.kalil.med.ModuleState,
    ) : ViewModel() {
        private val _show = MutableStateFlow(false)
        val show: StateFlow<Boolean> = _show

        /** 009 P13: the module's items are listed only while it is on. */
        val moduleOn: StateFlow<Boolean> =
            module.enabled.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false)

        init {
            viewModelScope.launch {
                val s = settings.current()
                val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
                val updated = info != null && info.lastUpdateTime > info.firstInstallTime
                val notes = context.getString(R.string.whats_new_version)
                when {
                    WhatsNew.shouldShow(s.whatsNewSeen, notes, BuildConfig.VERSION_NAME, s.onboardingDone, updated) ->
                        _show.value = true
                    // Fresh install: remember this version, nothing to announce.
                    s.whatsNewSeen == null && s.onboardingDone ->
                        settings.setWhatsNewSeen(WhatsNew.base(BuildConfig.VERSION_NAME))
                }
            }
        }

        fun dismiss() = viewModelScope.launch {
            _show.value = false
            settings.setWhatsNewSeen(context.getString(R.string.whats_new_version))
        }
    }

/**
 * Hosted on Today: appears once after an update. 014 T692 (owner #8): [onWalk] adds „להראות לך איפה הכל?“ — it ends
 * What's new exactly as „הבנתי“ does (the existing `whats_new_seen`, so it is offered once) and starts the walk, which
 * stores nothing.
 */
@Composable
fun WhatsNewOnUpdate(viewModel: WhatsNewViewModel = hiltViewModel(), onWalk: (() -> Unit)? = null) {
    val show by viewModel.show.collectAsStateWithLifecycle()
    val moduleOn by viewModel.moduleOn.collectAsStateWithLifecycle()
    if (show) {
        WhatsNewDialog(
            onDismiss = { viewModel.dismiss() },
            moduleOn = moduleOn,
            onWalk = onWalk?.let { walk ->
                {
                    viewModel.dismiss()
                    walk()
                }
            },
        )
    }
}

/** [onWalk]: the walk offer (only after an update, T692); Settings › About shows the notes alone. */
@Composable
fun WhatsNewDialog(onDismiss: () -> Unit, moduleOn: Boolean = false, onWalk: (() -> Unit)? = null) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.whats_new_title, ltr(WhatsNew.base(BuildConfig.VERSION_NAME)))) },
        text = {
            // FT2-07: the release's own items, and the list scrolls (large text never cuts it off).
            Column(
                Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WhatsNew.items(
                    stringArrayResource(R.array.whats_new_items).toList(),
                    stringArrayResource(R.array.whats_new_items_med).toList(),
                    ModuleGate.visible(ModuleEntry.WHATS_NEW_LINE, moduleOn),
                ).forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.whats_new_ok)) } },
        dismissButton = onWalk?.let { walk ->
            { TextButton(onClick = walk) { Text(stringResource(R.string.whats_new_walk)) } }
        },
    )
}

/** Settings › About: the installed version and "What's new" (T093). */
@Composable
fun AboutSection(
    /** 013 T649 (§5 side margin 16): Settings pads it itself; About › „מה זה קליל“ already sits in a 16 dp list. */
    modifier: Modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val modules: app.kalil.ui.med.ModulesViewModel = hiltViewModel()
    val moduleOn by modules.on.collectAsStateWithLifecycle()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_about),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.about_version, ltr(BuildConfig.VERSION_NAME)),
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.whats_new_open))
        }
        CrashReportShare()
        DataCredits() // 006 T509 (FR-B11, A-22): the bank's sources
        DiagnosticsSection() // 005 T473 (A-1): the Snap loop, on this phone only
    }
    if (open) WhatsNewDialog(onDismiss = { open = false }, moduleOn = moduleOn == true)
}

/**
 * 010 T593 (FR-L51, A-24): the latest crash report, kept privately, leaves only through the share sheet he opens.
 * Shown only while a report exists.
 */
@Composable
private fun CrashReportShare() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val latest = androidx.compose.runtime.remember { app.kalil.diagnostics.CrashLog.latest(context) } ?: return
    Text(stringResource(R.string.about_share_crash_hint), style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(
        onClick = {
            runCatching {
                context.startActivity(
                    app.kalil.diagnostics.CrashLog.shareIntent(context, latest)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("about_share_crash"),
    ) { Text(stringResource(R.string.about_share_crash)) }
}

/** 006 T509 (FR-B11, D-66): the food bank's sources, credited as their licences ask. */
@Composable
fun DataCredits() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.about_food_data),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.credit_moh), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.credit_usda), style = MaterialTheme.typography.bodyMedium)
    }
}
