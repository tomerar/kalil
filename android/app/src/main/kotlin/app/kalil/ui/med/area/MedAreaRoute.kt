package app.kalil.ui.med.area

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.notify.AlarmChannel
import app.kalil.ui.areas.AreaScaffold
import app.kalil.ui.med.DeleteDialog
import app.kalil.ui.med.MedIntro
import app.kalil.ui.med.leafletOf
import app.kalil.ui.med.withScheme

/** What the area shows on top of the page. */
private enum class MedMode { AREA, FORM, ABOUT }

/**
 * 016 T730b: the medication area — the intro once, then (with nothing yet) the form, then [MedAreaScreen] (FR-MA04).
 * The mark sheet (T731), the feel
 * sheet and „ידע קצר“ (T733) are the area's own; „כלים“ is `MedToolsDest` (T734a). „מנה נוספת“ and an as-needed
 * row's „רשום מנה“ open the mark sheet for a dose with no due (T734d, replacing the 1.9.6 place). The add and edit
 * entries open the form (T734c: [MedFormRoute], its questions in [MedFormDialogs]).
 */
@Composable
fun MedAreaHost(
    onBack: () -> Unit,
    onOpenChanges: () -> Unit,
    /** FR-MA80: „איך קליל מחשב את המגמה“ → About › „איך קליל מחשב“ › „קו המגמה“. */
    onOpenTrend: () -> Unit = {},
    /** FR-MA94: „כלים“ → `MedToolsDest` (T734a). */
    onOpenTools: () -> Unit = {},
    /** 1.9.8 BUG-209: Tools opened on History (the hero's site chip). */
    onOpenHistory: () -> Unit = {},
    viewModel: MedAreaViewModel = hiltViewModel(),
    modules: app.kalil.ui.med.ModulesViewModel = hiltViewModel(),
    feelVm: MedFeelViewModel = hiltViewModel(),
    formVm: MedFormViewModel = hiltViewModel(key = MED_FORM_VM_KEY),
) {
    app.kalil.ui.med.MedColors {
        val ui by viewModel.ui.collectAsStateWithLifecycle()
        val feel by feelVm.ui.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val context = LocalContext.current
        val uri = LocalUriHandler.current
        var mode by rememberSaveable { mutableStateOf(MedMode.AREA) }
        var editing by rememberSaveable { mutableStateOf<String?>(null) }
        var help by rememberSaveable { mutableStateOf(false) }
        // FR-MA81 / FR-MA91: the feel sheet and „ידע קצר“.
        var feelOpen by rememberSaveable { mutableStateOf(false) }
        var learnOpen by rememberSaveable { mutableStateOf(false) }
        val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
            .let { it == "iw" || it == "he" }
        LaunchedEffect(hebrew) { feelVm.setHebrew(hebrew) }
        // FR-MA40: the open mark sheet — "" the hero's, else a row's medication id.
        var sheetOf by rememberSaveable { mutableStateOf<String?>(null) }
        // T734d: the open extra-dose sheet — the medication id.
        var extraOf by rememberSaveable { mutableStateOf<String?>(null) }
        // FR-MA74 / FR-MA80 / FR-MA72: the chart's sheets — the level ones keyed by the medication id.
        var howLevelOf by rememberSaveable { mutableStateOf<String?>(null) }
        var tableOf by rememberSaveable { mutableStateOf<String?>(null) }
        var howWeight by rememberSaveable { mutableStateOf(false) }
        val notificationsOff = notificationsOff(ui)
        // FR-RX04 kept (P9): ⋮ › „כבה את הליווי“ hides at once and offers Undo here; without Undo the area closes.
        var hiddenUndo by remember { mutableStateOf<app.kalil.med.MedUndo?>(null) }
        val hiddenText = stringResource(R.string.med_hidden_snack)
        val undoLabel = stringResource(R.string.action_undo)
        hiddenUndo?.let { token ->
            LaunchedEffect(token) {
                val r = snackbar.showSnackbar(
                    hiddenText,
                    actionLabel = undoLabel,
                    duration = androidx.compose.material3.SnackbarDuration.Long,
                )
                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) modules.undo(token) else onBack()
                hiddenUndo = null
            }
        }
        androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
            viewModel.refresh()
            feelVm.refresh()
            onPauseOrDispose {}
        }
        // FR-MA45: a mark from the DUE pill plays the confirm moment once it is written (never for „already marked“).
        var pillPending by remember { mutableStateOf(false) }
        var confirming by remember { mutableStateOf(false) }
        MarkLines(viewModel, snackbar) { written ->
            if (pillPending && written) confirming = true
            pillPending = false
        }
        if (feelOpen) {
            // 1.8 FR-RX34, kept (the safer choice): a red-flag symptom opens the help card by itself, once.
            MedFeelHost(feelVm, ui.learn.glp1, leafletOf(ui.medications), onDismiss = { feelOpen = false }) {
                help =
                    true
            }
        }
        if (learnOpen) MedLearnSheet(ui.learn.cards, ui.learn.pick(feel.gap != null)) { learnOpen = false }
        if (help) MedHelpSheet(leafletOf(ui.medications)) { help = false }
        MedFormDialogs(formVm, snackbar)
        sheetOf?.let { which ->
            val sheet = ui.sheetFor(which.ifEmpty { null })
            if (sheet == null) {
                sheetOf = null
            } else {
                MedMarkSheet(
                    sheet,
                    now = androidx.compose.runtime.remember(which) { viewModel.now() },
                    zone = ui.zone,
                    onDone = { at, site ->
                        viewModel.markFromSheet(sheet, at, site)
                        sheetOf = null
                    },
                    onDismiss = { sheetOf = null },
                )
            }
        }
        extraOf?.let { id ->
            val sheet = remember(id) { viewModel.extraSheet(id) }
            if (sheet == null) {
                extraOf = null
            } else {
                MedMarkSheet(
                    sheet,
                    now = remember(id) { viewModel.now() },
                    zone = ui.zone,
                    onDone = { at, site ->
                        viewModel.logExtra(sheet, at, site)
                        extraOf = null
                    },
                    onDismiss = { extraOf = null },
                )
            }
        }
        howLevelOf?.let { id ->
            ui.charts.firstOrNull { it.med.id == id }?.level?.let { HowLevelSheet(it) { howLevelOf = null } }
        }
        tableOf?.let { id ->
            ui.charts.firstOrNull { it.med.id == id }?.level?.let { LevelTableSheet(it) { tableOf = null } }
        }
        if (howWeight) {
            HowWeightSheet(onDismiss = { howWeight = false }, onOpenTrend = {
                howWeight = false
                onOpenTrend()
            })
        }
        if (!ui.loaded) return@MedColors
        if (!ui.introSeen) {
            AreaScaffold(R.string.area_med, onBack, onOpenChanges, snackbar) {
                // FR-MA04: the intro once, then the form (when there is nothing yet), then the area.
                item {
                    MedIntro(onOk = {
                        viewModel.introSeen()
                        if (ui.medications.isEmpty()) {
                            editing = null
                            mode = MedMode.FORM
                        }
                    })
                }
            }
            return@MedColors
        }
        when (mode) {
            MedMode.FORM -> {
                val id = editing
                BackHandler { mode = MedMode.AREA }
                AreaScaffold(R.string.area_med, { mode = MedMode.AREA }, onOpenChanges, snackbar) {
                    item(key = "form") { MedFormRoute(id, { mode = MedMode.AREA }, formVm) }
                }
            }
            MedMode.ABOUT -> {
                BackHandler { mode = MedMode.AREA }
                AreaScaffold(R.string.area_med, { mode = MedMode.AREA }, onOpenChanges, snackbar) {
                    item { MedIntro(onOk = { mode = MedMode.AREA }) }
                    // SC-MA2 row 25 (drift D16-03): the 1.8 footer line lives in „על הליווי“.
                    item { app.kalil.ui.med.MedFooter(Modifier.padding(horizontal = 16.dp).testTag(MED_FOOTER_TAG)) }
                }
            }
            MedMode.AREA -> {
                val extra = { id: String? -> extraOf = id }
                val heroSheet = { sheetOf = "" }
                val add = {
                    editing = null
                    mode = MedMode.FORM
                }
                MedAreaScreen(
                    ui,
                    feel = feel,
                    actions = MedAreaActions(
                        onBack = onBack,
                        onOpenChanges = onOpenChanges,
                        hero = MedHeroActions(
                            onSheet = heroSheet,
                            onSkip = viewModel::skipHero,
                            onLeaflet = { url -> withScheme(url)?.let { runCatching { uri.openUri(it) } } },
                            onHistory = onOpenHistory,
                        ),
                        onMarkNow = {
                            // 1.9.8 BUG-208: an injection's site is his to see before it is saved — the pill opens the
                            // mark sheet with the suggested site selected; a pill or other form still marks in one tap.
                            if (ui.hero?.med?.form == MedForm.INJECTION) {
                                heroSheet()
                            } else {
                                pillPending = true
                                viewModel.markHeroNow()
                            }
                        },
                        onSheet = heroSheet,
                        onFeel = { feelOpen = true },
                        onLearn = { learnOpen = true },
                        onTools = onOpenTools,
                        onAdd = add,
                        onRowMark = { id ->
                            // BUG-208: the same for a row's circle.
                            val injection = ui.medications.any { it.id == id && it.form == MedForm.INJECTION }
                            if (injection && ui.sheetFor(id) != null) sheetOf = id else viewModel.markRowNow(id)
                        },
                        onRow = { id ->
                            when {
                                ui.sheetFor(id) != null -> sheetOf = id
                                ui.medications.any { it.id == id && it.schedule == MedSchedule.NONE } -> extra(id)
                                else -> onOpenTools() // nothing to mark: its History is in Tools
                            }
                        },
                        onBought = viewModel::bought,
                        onHowLevel = { level -> howLevelOf = ui.charts.firstOrNull { it.level === level }?.med?.id },
                        onHowWeight = { howWeight = true },
                        onOpenTable = { level -> tableOf = ui.charts.firstOrNull { it.level === level }?.med?.id },
                        onHideHint = viewModel::hideLevelHint,
                        onHideAreaNew = viewModel::hideAreaNew,
                        onLog = { id -> extra(id) },
                        onFixNotifications = {
                            app.kalil.ui.handoff.SystemIntents.launch(
                                context,
                                app.kalil.ui.handoff.SystemIntents.channel(context, app.kalil.med.ModuleState.CHANNEL),
                            )
                        },
                    ),
                    notificationsOff = notificationsOff,
                    snackbar = snackbar,
                    confirming = confirming,
                    onConfirmed = { confirming = false },
                    menu = {
                        MedAreaMenu(
                            heroName = ui.hero?.med?.name,
                            onAdd = add,
                            onEdit = {
                                editing = ui.hero?.med?.id
                                mode = MedMode.FORM
                            },
                            onExtra = {
                                extra(ui.hero?.med?.id ?: ui.medications.firstOrNull { it.endedDay == null }?.id)
                            },
                            onAbout = { mode = MedMode.ABOUT },
                            onHelp = { help = true },
                            onOff = { modules.set(false) { token -> hiddenUndo = token } },
                            onDelete = { modules.deleteAll(onBack) },
                        )
                    },
                )
            }
        }
    }
}

/**
 * FR-MA14: a write's line is the P14 change bar (the journal group, with „בטל“, in the area's own sentences). Only
 * „already marked“ — nothing written — needs a line of its own. [onAnswer] hears whether each mark was written.
 */
@Composable
private fun MarkLines(viewModel: MedAreaViewModel, snackbar: SnackbarHostState, onAnswer: (Boolean) -> Unit) {
    val already = stringResource(R.string.med_already_marked)
    val answer by androidx.compose.runtime.rememberUpdatedState(onAnswer)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            answer(e != MedAreaEvent.AlreadyMarked)
            if (e == MedAreaEvent.AlreadyMarked) snackbar.showSnackbar(already)
        }
    }
}

/** FR-MA11 1: a timed medication while the phone blocks the dose channel (read again on resume). */
@Composable
private fun notificationsOff(ui: MedAreaUi): Boolean {
    val context = LocalContext.current
    var off by remember { mutableStateOf(false) }
    val timed = ui.medications.any { it.endedDay == null && it.schedule != MedSchedule.NONE && it.timeMin != null }
    androidx.lifecycle.compose.LifecycleResumeEffect(timed) {
        off = timed && !app.kalil.notify.NotifyAccess.allowed(context, AlarmChannel.MED_DOSE)
        onPauseOrDispose {}
    }
    return off
}

/**
 * FR-MA12: ⋮ — „הוסף תרופה“, „ערוך את {name}“, „מנה נוספת“ (+ the 1.8 line), „על הליווי“, „מתי לפנות לעזרה“,
 * „כבה את הליווי“ (D-78: hides everything, keeps the data) and „מחק את כל נתוני התרופות“ (the two-step delete).
 */
@Composable
@Suppress("LongParameterList") // one callback per menu item (FR-MA12)
fun MedAreaMenu(
    heroName: String?,
    onAdd: () -> Unit,
    onEdit: () -> Unit,
    onExtra: () -> Unit,
    onAbout: () -> Unit,
    onHelp: () -> Unit,
    onOff: () -> Unit,
    onDelete: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag(MED_MENU_TAG)) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.med_menu))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val item: @Composable (String, String, () -> Unit) -> Unit = { text, tag, onClick ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        open = false
                        onClick()
                    },
                    modifier = Modifier.testTag(tag),
                )
            }
            item(stringResource(R.string.med_add), "med_menu_add", onAdd)
            heroName?.let {
                item(stringResource(R.string.med_edit_cd, app.kalil.ui.components.isolate(it)), "med_menu_edit", onEdit)
            }
            DropdownMenuItem(
                text = {
                    androidx.compose.foundation.layout.Column {
                        Text(stringResource(R.string.medx_menu_extra))
                        Text(
                            stringResource(R.string.med_extra_line),
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                onClick = {
                    open = false
                    onExtra()
                },
                modifier = Modifier.testTag("med_menu_extra"),
            )
            item(stringResource(R.string.med_menu_about), "med_menu_about", onAbout)
            item(stringResource(R.string.med_help), "med_menu_help", onHelp)
            item(stringResource(R.string.medx_menu_off), "med_menu_off", onOff)
            item(stringResource(R.string.medx_menu_delete), "med_menu_delete") { step = 1 }
        }
    }
    if (step > 0) {
        DeleteDialog(
            step = step,
            onNext = { step = 2 },
            onConfirm = {
                step = 0
                onDelete()
            },
            onCancel = { step = 0 },
        )
    }
}

const val MED_MENU_TAG = "med_menu"
const val MED_FOOTER_TAG = "med_footer"
