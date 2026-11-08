package app.kalil.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.i18n.AppLanguage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            LanguageSection()
            AppearanceSection()
            BackupSettingsSection(onMessage = { scope.launch { snackbar.showSnackbar(it) } })
            HabitSettingsSection()
            MovementSettingsSection()
            ReminderSettingsSection()
            HealthSettingsSection()
            AiSettingsSection()
            ClaudeSyncSection()
            AboutSection()
        }
    }
}

/** Settings › Language (ux-flows §10). Language names are shown in their own script. */
@Composable
private fun LanguageSection(viewModel: LanguageViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()) {
    val shown = AppLanguage.fromTag(LocalConfiguration.current.locales[0].language)
    var selected by remember(shown) { mutableStateOf(shown) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.settings_language),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Column(Modifier.selectableGroup()) {
            AppLanguage.entries.forEach { language ->
                val label = when (language) {
                    AppLanguage.ENGLISH -> stringResource(R.string.language_english)
                    AppLanguage.HEBREW -> stringResource(R.string.language_hebrew)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = selected == language,
                            role = Role.RadioButton,
                            onClick = {
                                selected = language
                                viewModel.choose(language)
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected == language, onClick = null)
                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}

/** Settings › Language: the app language and profile.language (exported to Claude, used for AI answers). */
@dagger.hilt.android.lifecycle.HiltViewModel
class LanguageViewModel
    @javax.inject.Inject
    constructor(
        private val profiles: app.kalil.data.repo.ProfileRepository,
    ) : androidx.lifecycle.ViewModel() {
        /** Saves the profile first (backup, AI prompts), then switches the UI — a recreate can't race the save. */
        fun choose(language: AppLanguage) {
            viewModelScope.launch {
                val lang = if (language ==
                    AppLanguage.HEBREW
                ) {
                    app.kalil.core.model.Language.HE
                } else {
                    app.kalil.core.model.Language.EN
                }
                profiles.get()?.takeIf { it.language != lang }?.let { profiles.save(it.copy(language = lang)) }
                AppLanguage.apply(language)
            }
        }
    }
