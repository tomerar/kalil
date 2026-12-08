package app.kalil.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.i18n.AppLanguage
import app.kalil.ui.components.hhmm
import kotlinx.coroutines.launch
import app.kalil.ui.navigation.SettingsSection as S

/** 003 FR-E11 (audit §5): six places, each with its current state, + Advanced. Deep links open a place directly. */
enum class SettingsPlace {
    BACKUP,
    GOAL,
    REMINDERS,
    MY_DAY,
    WORKOUTS,
    PHOTO_AI,
    APPEARANCE,
    ADVANCED,

    /** 009 (FR-RX02, P13): in the hub after „יעד“, only while the module is on. */
    MEDICATION,
}

/** A deep-linked section lives in one place (Claude under Advanced; steps and scale weight under Workouts, N-07). */
fun placeOf(section: app.kalil.ui.navigation.SettingsSection): SettingsPlace = when (section) {
    app.kalil.ui.navigation.SettingsSection.BACKUP -> SettingsPlace.BACKUP
    app.kalil.ui.navigation.SettingsSection.REMINDERS -> SettingsPlace.REMINDERS
    app.kalil.ui.navigation.SettingsSection.MY_DAY -> SettingsPlace.MY_DAY
    app.kalil.ui.navigation.SettingsSection.WORKOUTS,
    app.kalil.ui.navigation.SettingsSection.STEPS,
    app.kalil.ui.navigation.SettingsSection.HEALTH,
    -> SettingsPlace.WORKOUTS
    app.kalil.ui.navigation.SettingsSection.PHOTO_AI -> SettingsPlace.PHOTO_AI
    app.kalil.ui.navigation.SettingsSection.LANGUAGE, app.kalil.ui.navigation.SettingsSection.APPEARANCE ->
        SettingsPlace.APPEARANCE
    app.kalil.ui.navigation.SettingsSection.CLAUDE -> SettingsPlace.ADVANCED
    app.kalil.ui.navigation.SettingsSection.MEDICATION -> SettingsPlace.MEDICATION
}

/**
 * 013 A-3, A-20 (placement-map rows 25, 27, 28): the place titles with a SMALL companion — „גיבוי“ BACKUP, „היום שלי“
 * FASTING (More › „צום“ lands there), „אימונים“ WATCH (the Health section lives there). Every other place has none: the
 * goal (weight, kcal), medication (P13) and the rest (not in FR-B05).
 */
internal fun placeBubble(place: SettingsPlace): app.kalil.ui.components.BubbleKind? = when (place) {
    SettingsPlace.BACKUP -> app.kalil.ui.components.BubbleKind.BACKUP
    SettingsPlace.MY_DAY -> app.kalil.ui.components.BubbleKind.FASTING
    SettingsPlace.WORKOUTS -> app.kalil.ui.components.BubbleKind.WATCH
    else -> null
}

/** Each place's one-line current state (FR-E11: "each shows its current value"). */
data class SettingsHubState(
    val backup: String = "",
    /** Re-audit A-02: "Goal 80 kg · 0.5 kg a week". */
    val goal: String = "",
    val reminders: String = "",
    val myDay: String = "",
    val workouts: String = "",
    val photo: String = "",
    val appearance: String = "",
    /** 009 (P13): null while the module is off — then the hub has no medication row at all. */
    val medication: String? = null,
)

@dagger.hilt.android.lifecycle.HiltViewModel
class SettingsHubViewModel
    @javax.inject.Inject
    constructor(
        @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
        private val settings: app.kalil.data.settings.SettingsStore,
        private val reminders: app.kalil.notify.ReminderRepository,
        private val movement: app.kalil.movement.MovementRepository,
        private val profiles: app.kalil.data.repo.ProfileRepository,
        private val module: app.kalil.med.ModuleState,
        private val meds: app.kalil.med.MedicationRepository,
    ) : androidx.lifecycle.ViewModel() {
        private val _state = kotlinx.coroutines.flow.MutableStateFlow(SettingsHubState())
        val state: kotlinx.coroutines.flow.StateFlow<SettingsHubState> = _state

        /** Re-read every time the hub shows (values change inside the places). */
        fun refresh() = viewModelScope.launch {
            val r = context.resources
            val s = settings.current()
            val last = s.lastBackupAt[app.kalil.data.settings.BackupLayer.FOLDER]
            val backup = when {
                s.backupFolderUri == null -> r.getString(R.string.hub_backup_off)
                last == null -> r.getString(R.string.hub_backup_none_yet)
                else -> r.getString(
                    R.string.hub_backup_last,
                    java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.SHORT,
                        java.text.DateFormat.SHORT,
                        r.configuration.locales[0],
                    )
                        .format(java.util.Date(last)),
                )
            }
            val all = reminders.all()
            val on = all.count { it.enabled }
            val quiet = all.firstOrNull()?.quiet
            val day = quiet?.let {
                r.getString(R.string.hub_my_day, hhmm(it.endMin), hhmm(Math.floorMod(it.startMin + HALF_HOUR, DAY)))
            }.orEmpty()
            val plans = movement.plans().count { it.deletedAt == null }
            val theme = app.kalil.ui.theme.KalilThemeName.entries.firstOrNull { it.name == settings.appearance().theme }
            val goal = profiles.get()?.let { p ->
                r.getString(R.string.hub_goal, fmtKg(p.goalWeightKg), fmtKg(p.paceKgPerWeek))
            }.orEmpty()
            val medication = if (ModuleGate.visible(ModuleEntry.HUB_PLACE, module.isOn())) {
                val n = meds.medications().count { it.endedDay == null }
                if (n == 0) r.getString(R.string.med_hub_none) else r.getQuantityString(R.plurals.med_hub_count, n, n)
            } else {
                null
            }
            _state.value = SettingsHubState(
                backup = backup,
                goal = goal,
                // Re-audit A-04: "N on" only when they can actually arrive.
                reminders = if (app.kalil.notify.canNotify(context)) {
                    r.getQuantityString(R.plurals.hub_reminders_on, on, on)
                } else {
                    r.getString(R.string.hub_reminders_blocked)
                },
                myDay = day,
                workouts = r.getQuantityString(R.plurals.hub_workouts, plans, plans),
                photo = r.getString(R.string.settings_claude_food_status), // D-52: recognition happens in Claude
                appearance = theme?.let { r.getString(themeLabel(it)) }.orEmpty(),
                medication = medication,
            )
        }

        private companion object {
            const val HALF_HOUR = 30
            const val DAY = 24 * 60
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    section: app.kalil.ui.navigation.SettingsSection? = null,
    onPasteFromClaude: () -> Unit = {},
    onOpenRecentlyDeleted: () -> Unit = {},
    onOpenMyFoods: () -> Unit = {},
    /** 011 T606: More › „שינויים“. */
    onOpenChanges: () -> Unit = {},
    /** 013 FR-C03 (A-15): „היעד שלי“ › „בדיקת בטיחות“. */
    onOpenSafetyCheck: () -> Unit = {},
    /** 013 FR-I02 (A-15): „היעד שלי“ › „איך זה מחושב?“; null = not shown. */
    onOpenHowCalculated: (() -> Unit)? = null,
) {
    // Deep link → that place directly; Back there returns to where he came from (never strands him, P4).
    var place by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(section?.let { placeOf(it) }) }
    val fromLink = section != null
    androidx.activity.compose.BackHandler(enabled = place != null && !fromLink) { place = null }
    // 009 FR-RX02: the module's place exists only while it is on (a deep link, or off from elsewhere → Advanced).
    val modules: app.kalil.ui.med.ModulesViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
    val moduleOn by modules.on.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(place, moduleOn) {
        if (place == SettingsPlace.MEDICATION && moduleOn == false) place = SettingsPlace.ADVANCED
    }
    val current = place
    if (current == null) {
        SettingsHub(onBack = onBack, onOpen = { place = it }, onOpenMyFoods = onOpenMyFoods)
    } else {
        SettingsPlaceScreen(
            current,
            section,
            onBack = { if (fromLink) onBack() else place = null },
            onOpenPlace = { place = it },
            onPasteFromClaude = onPasteFromClaude,
            onOpenRecentlyDeleted = onOpenRecentlyDeleted,
            onOpenChanges = onOpenChanges,
            onOpenSafetyCheck = onOpenSafetyCheck,
            onOpenHowCalculated = onOpenHowCalculated,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsHub(
    onBack: () -> Unit,
    onOpen: (SettingsPlace) -> Unit,
    onOpenMyFoods: () -> Unit = {},
    viewModel: SettingsHubViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(),
) {
    val hub by viewModel.state.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    Scaffold(topBar = { SettingsTopBar(stringResource(R.string.settings_title), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().verticalScroll(rememberScrollState()),
        ) {
            HubRow(Icons.Rounded.CloudDone, R.string.hub_backup, hub.backup) { onOpen(SettingsPlace.BACKUP) }
            HubRow(Icons.Rounded.Flag, R.string.hub_goal_title, hub.goal) { onOpen(SettingsPlace.GOAL) }
            hub.medication?.let { line ->
                HubRow(Icons.Rounded.MedicalServices, R.string.med_module_name, line) {
                    onOpen(SettingsPlace.MEDICATION)
                }
            }
            HubRow(Icons.Rounded.Notifications, R.string.hub_reminders, hub.reminders) {
                onOpen(SettingsPlace.REMINDERS)
            }
            HubRow(Icons.Rounded.WbTwilight, R.string.hub_my_day_title, hub.myDay) { onOpen(SettingsPlace.MY_DAY) }
            HubRow(Icons.Rounded.FitnessCenter, R.string.hub_workouts_title, hub.workouts) {
                onOpen(SettingsPlace.WORKOUTS)
            }
            // T412: My foods — foods, meals and recipes (also from the add sheet).
            HubRow(
                Icons.Rounded.Restaurant,
                R.string.my_foods_title,
                stringResource(R.string.my_foods_sub),
                onClick = onOpenMyFoods,
            )
            HubRow(Icons.Rounded.PhotoCamera, R.string.settings_ai, hub.photo) { onOpen(SettingsPlace.PHOTO_AI) }
            HubRow(Icons.Rounded.Palette, R.string.hub_appearance, hub.appearance) { onOpen(SettingsPlace.APPEARANCE) }
            HubRow(Icons.Rounded.Tune, R.string.hub_advanced, stringResource(R.string.hub_advanced_sub)) {
                onOpen(SettingsPlace.ADVANCED)
            }
        }
    }
}

@Composable
private fun HubRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: Int,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.padding(start = 16.dp).weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A Settings place's top bar (internal: 013 SC-B3 walks the place titles with their bubble). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    bubble: app.kalil.ui.components.BubbleKind? = null,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { app.kalil.ui.components.BubbleTitle(title, bubble) },
        actions = actions,
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPlaceScreen(
    place: SettingsPlace,
    section: app.kalil.ui.navigation.SettingsSection?,
    onBack: () -> Unit,
    onOpenPlace: (SettingsPlace) -> Unit = {},
    onPasteFromClaude: () -> Unit = {},
    onOpenRecentlyDeleted: () -> Unit = {},
    onOpenChanges: () -> Unit = {},
    onOpenSafetyCheck: () -> Unit = {},
    onOpenHowCalculated: (() -> Unit)? = null,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    // Inside Advanced, a deep link still lands on its card (Claude, steps), once (review M8).
    val tops = remember { androidx.compose.runtime.mutableStateMapOf<app.kalil.ui.navigation.SettingsSection, Int>() }
    val target = section?.let { tops[it] }
    var arrived by androidx.compose.runtime.saveable.rememberSaveable(section) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(section, target) {
        if (!arrived && target != null) {
            scroll.animateScrollTo(target)
            arrived = true
        }
    }

    @Composable
    fun Anchor(s: app.kalil.ui.navigation.SettingsSection, content: @Composable () -> Unit) =
        SettingsAnchor(s, onTop = { tops[s] = it }, content = content)
    val title = stringResource(
        when (place) {
            SettingsPlace.BACKUP -> R.string.hub_backup
            SettingsPlace.GOAL -> R.string.hub_goal_title
            SettingsPlace.REMINDERS -> R.string.hub_reminders
            SettingsPlace.MY_DAY -> R.string.hub_my_day_title
            SettingsPlace.WORKOUTS -> R.string.hub_workouts_title
            SettingsPlace.PHOTO_AI -> R.string.settings_ai
            SettingsPlace.APPEARANCE -> R.string.hub_appearance
            SettingsPlace.ADVANCED -> R.string.hub_advanced
            SettingsPlace.MEDICATION -> R.string.med_module_name
        },
    )
    var medAbout by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val hidden = stringResource(R.string.med_hidden_snack)
    val undoLabel = stringResource(R.string.action_undo)
    val keptEnded = stringResource(R.string.med_undo_kept_ended)
    val deleted = stringResource(R.string.med_deleted_snack)
    val modules: app.kalil.ui.med.ModulesViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
    // FR-RX04: off hides the module at once — the place closes into Advanced, the snackbar offers Undo (P9).
    val onHidden: (app.kalil.med.MedUndo) -> Unit = { token ->
        if (place == SettingsPlace.MEDICATION) onOpenPlace(SettingsPlace.ADVANCED)
        scope.launch {
            val r = snackbar.showSnackbar(hidden, actionLabel = undoLabel, duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) modules.undo(token)
        }
    }
    Scaffold(
        topBar = {
            SettingsTopBar(title, onBack, placeBubble(place)) {
                if (place == SettingsPlace.MEDICATION) {
                    app.kalil.ui.med.MedicationMenu(
                        onAbout = { medAbout = true },
                        onHidden = onHidden,
                        onDeleted = {
                            onOpenPlace(SettingsPlace.ADVANCED)
                            scope.launch { snackbar.showSnackbar(deleted) }
                        },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (place == SettingsPlace.GOAL) {
            // Re-audit A-02: the same two onboarding steps, filled in; Save returns to the list and says so.
            val vm: app.kalil.ui.onboarding.SetupViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
            androidx.compose.runtime.LaunchedEffect(Unit) { vm.editExisting() }
            val context = androidx.compose.ui.platform.LocalContext.current
            val saved = stringResource(R.string.day_saved)
            androidx.compose.foundation.layout.Box(Modifier.padding(padding).testTag("settings_GOAL")) {
                app.kalil.ui.onboarding.SetupRoute(
                    onDone = {
                        android.widget.Toast.makeText(context, saved, android.widget.Toast.LENGTH_SHORT).show()
                        onBack()
                    },
                    viewModel = vm,
                    onSafetyCheck = onOpenSafetyCheck,
                    onHowCalculated = onOpenHowCalculated,
                )
            }
            return@Scaffold
        }
        if (place == SettingsPlace.MY_DAY) {
            // FR-E04 / U-O-18: the same "Your day" screen (it scrolls itself), fasting below the meals.
            androidx.compose.foundation.layout.Box(Modifier.padding(padding).testTag("settings_MY_DAY")) {
                app.kalil.ui.onboarding.DaySetupRoute(
                    onDone = {},
                    fromSettings = true,
                    footer = {
                        FluidGoalSection() // T414d (L7): the daily drinks goal, with how drinks count
                        HabitSettingsSection(showMeals = false)
                    },
                )
            }
            return@Scaffold
        }
        Column(
            Modifier.padding(
                padding,
            ).consumeWindowInsets(padding).imePadding().verticalScroll(scroll).padding(bottom = 24.dp),
        ) {
            when (place) {
                SettingsPlace.BACKUP -> {
                    Anchor(S.BACKUP) {
                        BackupSettingsSection(onMessage = { scope.launch { snackbar.showSnackbar(it) } })
                    }
                    // 011 T606: every change of the last 30 days, each with its Undo.
                    HubRow(
                        Icons.Rounded.History,
                        R.string.changes_title,
                        stringResource(R.string.changes_kept_days),
                        onClick = onOpenChanges,
                    )
                    // DR-04 (FR-008): what he deleted in the last 30 days, with Restore.
                    HubRow(
                        Icons.Rounded.RestoreFromTrash,
                        R.string.recently_deleted_title,
                        stringResource(R.string.recently_deleted_sub),
                        onClick = onOpenRecentlyDeleted,
                    )
                }
                SettingsPlace.REMINDERS -> Anchor(S.REMINDERS) {
                    ReminderSettingsSection(onOpenMyDay = { onOpenPlace(SettingsPlace.MY_DAY) })
                }
                SettingsPlace.MY_DAY -> Unit // handled above
                SettingsPlace.GOAL -> Unit // handled above
                SettingsPlace.WORKOUTS -> {
                    Anchor(S.WORKOUTS) { MovementSettingsSection(stepsFirst = section == S.STEPS) }
                    // N-07: weight from his smart scale sits next to steps, not hidden under Advanced.
                    Anchor(S.HEALTH) { HealthSettingsSection() }
                }
                SettingsPlace.PHOTO_AI -> Anchor(S.PHOTO_AI) {
                    app.kalil.ui.claudemeal.ClaudeFoodSettingsSection(onPaste = onPasteFromClaude)
                }
                SettingsPlace.APPEARANCE -> {
                    Anchor(S.LANGUAGE) { LanguageSection() }
                    Anchor(S.APPEARANCE) { AppearanceSection() }
                }
                SettingsPlace.MEDICATION -> Anchor(S.MEDICATION) {
                    app.kalil.ui.med.MedicationPlace(
                        about = medAbout,
                        onAboutDone = { medAbout = false },
                        onSkip = onBack,
                        week4 = app.kalil.ui.med.week4Offer(),
                        onMessage = { text, token ->
                            scope.launch {
                                val r = snackbar.showSnackbar(
                                    text,
                                    actionLabel = token?.let { undoLabel },
                                    duration = if (token != null) SnackbarDuration.Long else SnackbarDuration.Short,
                                )
                                if (r == SnackbarResult.ActionPerformed && token != null) {
                                    modules.undo(token) { scope.launch { snackbar.showSnackbar(keptEnded) } }
                                }
                            }
                        },
                    )
                }
                SettingsPlace.ADVANCED -> {
                    // 009 FR-RX02: „מודולים נוספים“ — a deep link to the module while off lands here, highlighted.
                    app.kalil.ui.med.ModulesSection(
                        onOpened = { onOpenPlace(SettingsPlace.MEDICATION) },
                        onHidden = onHidden,
                        highlighted = section == S.MEDICATION,
                    )
                    Anchor(S.CLAUDE) { ClaudeSyncSection() }
                    RoundShareSection() // 008 FR-E27: the experiment, OFF by default
                    DismissedFoodsSection() // 006 T507 (A-10)
                    AboutSection()
                }
            }
        }
    }
}

/**
 * One section inside a Settings place, tagged `settings_<SECTION>` and reporting its top for deep links.
 * T495: a Column, never a Box — a section that emits several children stacks them, never draws them on top of
 * each other.
 */
@Composable
internal fun SettingsAnchor(
    s: app.kalil.ui.navigation.SettingsSection,
    onTop: (Int) -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .onGloballyPositioned { onTop(it.positionInParent().y.toInt()) }
            .testTag("settings_${s.name}"),
    ) { content() }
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
        private val module: app.kalil.med.ModuleState,
        private val meds: app.kalil.med.MedicationRepository,
    ) : androidx.lifecycle.ViewModel() {
        /** Saves the profile first (backup, Claude review), then switches the UI — a recreate can't race the save. */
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

private fun fmtKg(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
