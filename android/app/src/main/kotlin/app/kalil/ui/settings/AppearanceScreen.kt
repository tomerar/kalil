package app.kalil.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.settings.AppearanceSettings
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import app.kalil.ui.theme.KalilContrast
import app.kalil.ui.theme.KalilThemeName
import app.kalil.ui.theme.KalilThemeSpec
import app.kalil.ui.theme.LocalThemeReveal
import app.kalil.ui.theme.rememberReduceMotion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppearanceUiState(val appearance: AppearanceSettings = AppearanceSettings(), val trueBlack: Boolean = false)

@HiltViewModel
class AppearanceViewModel
    @Inject
    constructor(private val settings: SettingsStore) : ViewModel() {
        val state: StateFlow<AppearanceUiState> =
            combine(settings.appearanceFlow, settings.settings) { a, s -> AppearanceUiState(a, s.trueBlack) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), AppearanceUiState())

        suspend fun set(change: (AppearanceSettings) -> AppearanceSettings) =
            settings.setAppearance(change(settings.appearance()))

        /** F14 I1: the choice is saved first, then the reveal plays — a process death mid-reveal keeps it. */
        suspend fun pickTheme(name: KalilThemeName, reveal: suspend () -> Unit) {
            set { it.copy(theme = name.name) }
            reveal()
        }

        fun setTrueBlack(on: Boolean) = viewModelScope.launch { settings.setTrueBlack(on) }

        private companion object {
            const val STOP_MS = 5_000L
        }
    }

/** Settings › Appearance (002 T208, US-D2): theme, mode, contrast, reduce motion, true black. */
@Composable
fun AppearanceSection(viewModel: AppearanceViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val reveal = LocalThemeReveal.current
    val reduced = rememberReduceMotion()
    val haptics = rememberKalilHaptics()
    val context = androidx.compose.ui.platform.LocalContext.current
    val dark = androidx.compose.foundation.isSystemInDarkTheme().let { system ->
        when (state.appearance.mode) {
            "LIGHT" -> false
            "DARK" -> true
            else -> system
        }
    }
    AppearanceContent(
        state = state,
        dark = dark,
        onTheme = { name, from ->
            if (name.name == state.appearance.theme) return@AppearanceContent // already this theme
            haptics.perform(KalilHaptic.CONFIRM)
            scope.launch {
                val contrast = app.kalil.ui.theme.resolveContrast(state.appearance.contrast, context)
                val bg = KalilThemeSpec(name, dark, contrast, state.trueBlack).colorScheme().background
                viewModel.pickTheme(name) { reveal.play(from, bg, reduced) {} }
            }
        },
        onMode = { m -> scope.launch { viewModel.set { it.copy(mode = m) } } },
        onContrast = { c -> scope.launch { viewModel.set { it.copy(contrast = c) } } },
        onReduceMotion = { on -> scope.launch { viewModel.set { it.copy(reduceMotion = on) } } },
        onTrueBlack = viewModel::setTrueBlack,
    )
}

@Composable
fun AppearanceContent(
    state: AppearanceUiState,
    dark: Boolean,
    onTheme: (KalilThemeName, Offset) -> Unit,
    onMode: (String) -> Unit,
    onContrast: (String) -> Unit,
    onReduceMotion: (Boolean) -> Unit,
    onTrueBlack: (Boolean) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.settings_appearance),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.appearance_theme), style = MaterialTheme.typography.bodyLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KalilThemeName.entries.forEach { name ->
                Swatch(name, dark, selected = state.appearance.theme == name.name, onTheme)
            }
        }
        Text(stringResource(R.string.appearance_mode), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "SYSTEM" to R.string.appearance_system,
                "LIGHT" to R.string.appearance_light,
                "DARK" to R.string.appearance_dark,
            )
                .forEach { (m, label) ->
                    FilterChip(state.appearance.mode == m, onClick = {
                        onMode(m)
                    }, label = { Text(stringResource(label)) })
                }
        }
        Text(stringResource(R.string.appearance_contrast), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "SYSTEM" to R.string.appearance_system,
                "STANDARD" to R.string.appearance_contrast_standard,
                "MEDIUM" to R.string.appearance_contrast_medium,
                "HIGH" to R.string.appearance_contrast_high,
            ).forEach { (c, label) ->
                FilterChip(state.appearance.contrast == c, onClick = {
                    onContrast(c)
                }, label = { Text(stringResource(label)) })
            }
        }
        LabeledSwitch(stringResource(R.string.appearance_reduce_motion), state.appearance.reduceMotion, onReduceMotion)
        LabeledSwitch(stringResource(R.string.appearance_true_black), state.trueBlack, onTrueBlack)
    }
}

@Composable
private fun Swatch(name: KalilThemeName, dark: Boolean, selected: Boolean, onPick: (KalilThemeName, Offset) -> Unit) {
    val scheme = remember(name, dark) { KalilThemeSpec(name, dark, KalilContrast.STANDARD).colorScheme() }
    var center = Offset.Zero
    val label = stringResource(themeLabel(name))
    // Swatch + name are one selectable target (TalkBack: "Ocean, radio button, selected").
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable { onPick(name, center) },
    ) {
        Surface(
            shape = CircleShape,
            color = scheme.primary,
            modifier = Modifier
                .size(48.dp)
                .onGloballyPositioned { center = it.boundsInRoot().center }
                .border(if (selected) 3.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        ) {
            if (selected) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = scheme.onPrimary) }
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

internal fun themeLabel(name: KalilThemeName) = when (name) {
    KalilThemeName.KALIL -> R.string.theme_kalil
    KalilThemeName.FOREST -> R.string.theme_forest
    KalilThemeName.OCEAN -> R.string.theme_ocean
    KalilThemeName.SUNSET -> R.string.theme_sunset
    KalilThemeName.MONO -> R.string.theme_mono
}
