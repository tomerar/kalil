package app.kalil.ui.med.area

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.med.Ingredient
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedFormRules
import app.kalil.core.med.MedNameSuggestions
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.SitesOff
import app.kalil.core.reminders.QuietHours
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.ui.components.byContent
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.med.Hint
import app.kalil.ui.med.formName
import app.kalil.ui.med.withScheme
import app.kalil.ui.settings.TimeDialog
import app.kalil.ui.theme.KalilTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/**
 * 016 T734c (FR-MA100…MA106, A-5): the medication form. A new one is 3 short steps — what, when, dose and
 * instructions — each with „המשך“; an edit is every field on one page. Every limit shows a counter from 80 % and stops
 * at the limit with „הגעת למקסימום“ (FR-MA103) — nothing is cut. The ingredient is a suggestion from the name he can
 * change (FR-MA102); the mg number is his own, never read from the dose text (FR-MA104, D-80). Sites live in Tools.
 */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod")
fun MedFormPage(
    initial: MedicationEntity?,
    today: LocalDate,
    quiet: QuietHours,
    /** A-5: the day a weekly change starts when this week's dose is marked (null = no line). */
    planStart: suspend (MedDraft) -> LocalDate?,
    onSave: (MedDraft) -> Unit,
    onCancel: () -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var form by rememberSaveable { mutableStateOf(initial?.form ?: MedForm.INJECTION) }
    // FR-MA102: prefilled from the name until he picks one himself; "" = „אחר / לא יודע“.
    var ingredient by rememberSaveable {
        mutableStateOf((initial?.ingredient ?: MedFormRules.ingredientOf(initial?.name.orEmpty()))?.name.orEmpty())
    }
    var picked by rememberSaveable { mutableStateOf(initial?.ingredient != null) }
    var schedule by rememberSaveable { mutableStateOf(initial?.schedule ?: MedSchedule.WEEKLY) }
    var weekday by rememberSaveable { mutableIntStateOf(initial?.weekday ?: today.dayOfWeek.value) }
    var time by rememberSaveable { mutableIntStateOf(initial?.timeMin ?: DEFAULT_TIME) }
    var start by rememberSaveable { mutableStateOf(initial?.startDay ?: today.toString()) }
    var reminderOn by rememberSaveable { mutableStateOf(initial?.reminderOn ?: true) }
    var eveOn by rememberSaveable { mutableStateOf(initial?.eveOn ?: true) }
    var eveMin by rememberSaveable { mutableIntStateOf(initial?.eveMin ?: MedicationEntity.DEFAULT_EVE_MIN) }
    var dose by rememberSaveable { mutableStateOf(initial?.doseText ?: "") }
    var mg by rememberSaveable { mutableStateOf(initial?.doseMg?.let(::mgPlain).orEmpty()) }
    var instructions by rememberSaveable { mutableStateOf(initial?.instructions ?: "") }
    var leaflet by rememberSaveable { mutableStateOf(initial?.leafletUrl ?: "") }
    var supplyOpen by rememberSaveable { mutableStateOf(initial?.supplyPerPack != null) }
    var per by rememberSaveable { mutableStateOf(initial?.supplyPerPack?.toString().orEmpty()) }
    var left by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }

    val ing = Ingredient.entries.firstOrNull { it.name == ingredient }
    val mgShown = form == MedForm.INJECTION && ing != null

    fun draft() = MedDraft(
        name = name,
        form = form,
        schedule = schedule,
        weekday = weekday.takeIf { schedule == MedSchedule.WEEKLY },
        timeMin = time.takeIf { schedule != MedSchedule.NONE },
        doseText = dose,
        instructions = instructions,
        leafletUrl = leaflet.takeIf { it.isNotBlank() }?.let(::withScheme),
        startDay = start,
        sitesOff = initial?.sitesOff?.let(SitesOff::decode) ?: SitesOff.DEFAULT_OFF,
        reminderOn = reminderOn,
        ingredient = ing,
        doseMg = MedFormRules.parseMg(mg).takeIf { mgShown },
        eveOn = eveOn,
        eveMin = eveMin,
        // Folding only hides the fields; clearing „כמה מנות“ stops counting (as Tools' sheet).
        supplyPerPack = per.toIntOrNull()?.takeIf { it in 1..MedicationRepository.SUPPLY_MAX },
        // A new pen / pack with nothing typed for "left" starts full (assumed, ops/questions.md).
        supplyLeft = left.toIntOrNull() ?: per.toIntOrNull().takeIf { initial == null },
    )
    val newOne = initial == null
    val nameOk = name.isNotBlank()
    val doseOk = dose.isNotBlank()
    val mgOk = !mgShown || mg.isBlank() || MedFormRules.parseMg(mg) != null
    if (newOne && step > 1) BackHandler { step-- }

    Column(Modifier.padding(16.dp).testTag(MED_FORM_TAG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(if (newOne) R.string.med_form_title_new else R.string.med_form_title_edit),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (newOne) {
            Text(
                stringResource(R.string.medx_form_step, step),
                style = MaterialTheme.typography.labelLarge,
                color = KalilTheme.area.med.text,
                modifier = Modifier.testTag(MED_FORM_STEP_TAG).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (!newOne || step == 1) {
            Section(R.string.medx_form_what)
            NameField(name, tried && !nameOk) {
                name = it
                if (!picked) ingredient = MedFormRules.ingredientOf(it)?.name.orEmpty()
            }
            Label(R.string.med_form_form)
            Chips(MedForm.entries, form, { formName(it) }, ::formTag) { form = it }
            Label(R.string.medx_ingredient)
            Chips(INGREDIENTS, ingredient, { ingredientName(it) }, ::ingredientTag) {
                ingredient = it
                picked = true
            }
        }
        if (!newOne || step == 2) {
            Section(R.string.medx_form_when)
            Chips(MedSchedule.entries, schedule, { scheduleName(it) }, ::scheduleTag) { schedule = it }
            When(
                WhenFields(schedule, weekday, time, start, reminderOn, eveOn, eveMin),
                quiet,
                WhenActions(
                    onWeekday = { weekday = it },
                    onTime = { time = it },
                    onStart = { start = it },
                    onReminder = { reminderOn = it },
                    onEve = { eveOn = it },
                    onEveMin = { eveMin = it },
                ),
            )
            if (!newOne) PlanLine(schedule, weekday, time) { planStart(draft()) }
        }
        if (!newOne || step == 3) {
            Section(R.string.medx_form_dose)
            LimitedField(
                dose,
                { dose = it },
                MedicationRepository.DOSE_MAX,
                FieldLook(R.string.medx_dose_text, MED_FORM_DOSE_TAG, placeholder = R.string.med_form_dose_hint),
                isError = tried && !doseOk,
            )
            Hint(R.string.med_form_dose_note)
            if (mgShown) MgField(mg, tried && !mgOk) { mg = it }
            LimitedField(
                instructions,
                { instructions = it },
                MedicationRepository.INSTRUCTIONS_MAX,
                FieldLook(R.string.medx_instructions, MED_FORM_INSTRUCTIONS_TAG, singleLine = false),
            )
            OutlinedTextField(
                value = leaflet,
                textStyle = LocalTextStyle.current.byContent(),
                onValueChange = { leaflet = it.trim() },
                label = { Text(stringResource(R.string.medx_form_leaflet)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag(MED_FORM_LEAFLET_TAG),
            )
            SupplyFold(supplyOpen, per, left, onOpen = { supplyOpen = !supplyOpen }, onPer = { per = it }) {
                left = it
            }
        }
        val missing = when {
            !newOne -> !nameOk || !doseOk || !mgOk
            step == 1 -> !nameOk
            step == 3 -> !doseOk || !mgOk
            else -> false
        }
        if (tried && missing) {
            Text(
                stringResource(R.string.med_form_required),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Buttons(
            newOne = newOne,
            step = step,
            onBack = { if (newOne && step > 1) step-- else onCancel() },
            onNext = {
                tried = true
                when {
                    missing -> Unit
                    newOne && step < LAST_STEP -> {
                        tried = false
                        step++
                    }
                    else -> onSave(draft())
                }
            },
        )
    }
}

/** The form's view model key: the page and its dialogs share one instance in the destination. */
const val MED_FORM_VM_KEY = "med-form"

/** T734c: the form page on [viewModel] — the add ([id] null) or the edit; [onDone] after the save or „ביטול“. */
@Composable
fun MedFormRoute(id: String?, onDone: () -> Unit, viewModel: MedFormViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    if (!ui.loaded) return
    MedFormPage(
        initial = ui.medications.firstOrNull { it.id == id },
        today = ui.today,
        quiet = ui.quiet,
        planStart = { viewModel.planStart(id, it) },
        onSave = { viewModel.save(it, id, onDone) },
        onCancel = onDone,
    )
}

/**
 * The questions after a save, hosted by the destination (they outlive the page): the 1.8 first-dose question after a
 * new one (FR-L42) and the mg backfill (FR-MA105); the 5-medication limit as a line.
 */
@Composable
fun MedFormDialogs(viewModel: MedFormViewModel, snackbar: SnackbarHostState) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val first by viewModel.firstDose.collectAsStateWithLifecycle()
    val backfill by viewModel.backfill.collectAsStateWithLifecycle()
    val tooMany = stringResource(R.string.med_form_too_many)
    LaunchedEffect(viewModel) { viewModel.events.collect { snackbar.showSnackbar(tooMany) } }
    first?.let { ask ->
        app.kalil.ui.med.FirstDoseDialog(ask, ui.zone, ui.today, onYes = { viewModel.answerFirst(it) }, onNotYet = {
            viewModel.notYet()
        })
    }
    backfill?.let { ask -> MgBackfillDialog(ask) { viewModel.answerBackfill(it) } }
}

/** FR-MA105: the backfill question, his own yes or no. */
@Composable
fun MgBackfillDialog(ask: BackfillAsk, onAnswer: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAnswer(false) },
        text = {
            Text(
                pluralStringResource(
                    R.plurals.medx_mg_backfill,
                    ask.count,
                    stringResource(R.string.medx_mg_value, mgText(ask.mg)),
                    ask.count,
                    ask.text,
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onAnswer(true) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(MED_BACKFILL_YES_TAG),
            ) { Text(stringResource(R.string.medx_mg_backfill_yes), color = KalilTheme.area.med.text) }
        },
        dismissButton = {
            TextButton(
                onClick = { onAnswer(false) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(MED_BACKFILL_NO_TAG),
            ) { Text(stringResource(R.string.medx_mg_backfill_no), color = KalilTheme.area.med.text) }
        },
    )
}

/** A-5: „המנה של השבוע כבר סומנה. היום החדש מתחיל מ{day} {date}.“ — read again when the plan changes. */
@Composable
private fun PlanLine(schedule: MedSchedule, weekday: Int, time: Int, read: suspend () -> LocalDate?) {
    var day by rememberSaveable { mutableStateOf<String?>(null) }
    val latest by rememberUpdatedState(read)
    LaunchedEffect(schedule, weekday, time) { day = latest()?.toString() }
    val date = day?.let(LocalDate::parse) ?: return
    val locale = LocalConfiguration.current.locales[0]
    Text(
        stringResource(
            R.string.medx_sched_moved,
            date.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
            ltr("${date.dayOfMonth}.${date.monthValue}"),
        ),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag(MED_FORM_PLAN_LINE_TAG).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Step 2's fields besides the schedule chips. */
private data class WhenFields(
    val schedule: MedSchedule,
    val weekday: Int,
    val time: Int,
    val start: String,
    val reminderOn: Boolean,
    val eveOn: Boolean,
    val eveMin: Int,
)

private class WhenActions(
    val onWeekday: (Int) -> Unit,
    val onTime: (Int) -> Unit,
    val onStart: (String) -> Unit,
    val onReminder: (Boolean) -> Unit,
    val onEve: (Boolean) -> Unit,
    val onEveMin: (Int) -> Unit,
)

@Composable
private fun When(f: WhenFields, quiet: QuietHours, a: WhenActions) {
    if (f.schedule == MedSchedule.NONE) {
        Hint(R.string.med_form_none_sub)
    } else {
        if (f.schedule == MedSchedule.WEEKLY) {
            Label(R.string.med_form_day)
            val locale = LocalConfiguration.current.locales[0]
            Chips(SUNDAY_FIRST, f.weekday, { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, locale) }, {
                "med_form_day_$it"
            }, a.onWeekday)
        }
        TimeButton(R.string.med_form_time, f.time, MED_FORM_TIME_TAG, a.onTime)
        // FR-RX17 (NC-7 (a)): the dose rings at his time, quiet hours or not — said once, plainly.
        if (quiet.contains(f.time)) Hint(R.string.med_form_quiet)
    }
    app.kalil.ui.med.StartDay(f.start, a.onStart, KalilTheme.area.med.text)
    if (f.schedule != MedSchedule.NONE) {
        SwitchRow(R.string.medx_rem_dose, f.reminderOn, MED_FORM_REMINDER_TAG, a.onReminder)
    }
    if (f.schedule == MedSchedule.WEEKLY) {
        SwitchRow(R.string.medx_eve_on, f.eveOn, MED_FORM_EVE_TAG, a.onEve)
        if (f.eveOn) TimeButton(R.string.medx_eve_at, f.eveMin, MED_FORM_EVE_TIME_TAG, a.onEveMin)
    }
}

@Composable
private fun TimeButton(label: Int, minute: Int, tag: String, onPick: (Int) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { picking = true }, modifier = Modifier.heightIn(min = 48.dp).testTag(tag)) {
        Text(stringResource(label, ltr(hhmm(minute))), color = KalilTheme.area.med.text)
    }
    if (picking) {
        TimeDialog(minute, onDismiss = { picking = false }) {
            picking = false
            onPick(it)
        }
    }
}

/** The name, with NC-4's short list under it while he types (free text always wins). */
@Composable
private fun NameField(name: String, error: Boolean, onName: (String) -> Unit) {
    LimitedField(
        name,
        onName,
        MedicationRepository.NAME_MAX,
        FieldLook(R.string.med_form_name, MED_FORM_NAME_TAG, placeholder = R.string.med_form_name_hint),
        isError = error,
    )
    val suggestions = MedNameSuggestions.suggest(name)
    if (suggestions.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { s ->
                SuggestionChip(onClick = { onName(s) }, label = { Text(s) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
    }
}

/** FR-MA104: the optional mg number — digits and one separator; > 0 and < 1,000 to save. */
@Composable
private fun MgField(mg: String, error: Boolean, onMg: (String) -> Unit) {
    OutlinedTextField(
        value = mg,
        onValueChange = { if (MedFormRules.mgTyping(it)) onMg(it) },
        label = { Text(stringResource(R.string.medx_dose_mg)) },
        singleLine = true,
        isError = error,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag(MED_FORM_MG_TAG),
    )
}

/** FR-MA63: optional and folded — doses per pen / pack and how many are left now. */
@Composable
private fun SupplyFold(
    open: Boolean,
    per: String,
    left: String,
    onOpen: () -> Unit,
    onPer: (String) -> Unit,
    onLeft: (String) -> Unit,
) {
    TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp).testTag(MED_FORM_SUPPLY_TAG)) {
        Text(
            (if (open) "▾ " else "▸ ") + stringResource(R.string.medx_form_supply),
            color = KalilTheme.area.med.text,
        )
    }
    if (open) {
        NumberField(per, R.string.medx_supply_per, MED_FORM_SUPPLY_PER_TAG, onPer)
        NumberField(left, R.string.medx_supply_now, MED_FORM_SUPPLY_NOW_TAG, onLeft)
    }
}

/** How a limited field looks: its label, tag, hint and lines. */
internal data class FieldLook(
    val label: Int,
    val tag: String,
    val placeholder: Int? = null,
    val singleLine: Boolean = true,
)

/**
 * FR-MA103: a text with a visible limit — a counter from 80 %, and at the limit the counter in the error colour with
 * „הגעת למקסימום“. A longer text is simply not taken (no cut, so nothing he typed is lost without a word).
 */
@Composable
internal fun LimitedField(
    value: String,
    onValue: (String) -> Unit,
    max: Int,
    look: FieldLook,
    isError: Boolean = false,
) {
    val atMax = value.length >= max
    OutlinedTextField(
        value = value,
        textStyle = LocalTextStyle.current.byContent(),
        onValueChange = { if (it.length <= max) onValue(it) },
        label = { Text(stringResource(look.label)) },
        placeholder = look.placeholder?.let { { Text(stringResource(it)) } },
        singleLine = look.singleLine,
        minLines = if (look.singleLine) 1 else 2,
        isError = isError,
        supportingText = if (MedFormRules.counterShown(value.length, max)) {
            {
                Row {
                    if (atMax) {
                        Text(
                            stringResource(R.string.medx_limit),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    } else {
                        Text("", Modifier.weight(1f))
                    }
                    val scheme = MaterialTheme.colorScheme
                    Text(
                        stringResource(R.string.medx_counter, value.length, max),
                        color = if (atMax) scheme.error else scheme.onSurfaceVariant,
                        modifier = Modifier.testTag("${look.tag}_counter"),
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth().testTag(look.tag),
    )
}

@Composable
private fun Buttons(newOne: Boolean, step: Int, onBack: () -> Unit, onNext: () -> Unit) {
    val roles = KalilTheme.area.med
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(MED_FORM_BACK_TAG),
        ) {
            Text(
                stringResource(if (newOne && step > 1) R.string.medx_form_back else R.string.action_cancel),
                color = roles.text,
            )
        }
        val last = !newOne || step == LAST_STEP
        Button(
            onClick = onNext,
            colors = ButtonDefaults.buttonColors(containerColor = roles.button, contentColor = roles.onButton),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                .testTag(if (last) MED_FORM_SAVE_TAG else MED_FORM_NEXT_TAG),
        ) { Text(stringResource(if (last) R.string.action_save else R.string.medx_form_next)) }
    }
}

@Composable
private fun Section(text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Label(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.titleSmall)

@Composable
private fun <T> Chips(
    items: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    tag: (T) -> String,
    onPick: (T) -> Unit,
) {
    val roles = KalilTheme.area.med
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onPick(item) },
                label = { Text(label(item)) },
                // DS-4: the chosen chip says so with a ✓ and the accent edge, never with its fill alone.
                leadingIcon = app.kalil.ui.med.chosenMark(item == selected),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = roles.container,
                    selectedLabelColor = roles.onContainer,
                    selectedLeadingIconColor = roles.onContainer,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = item == selected,
                    selectedBorderColor = roles.accent,
                    selectedBorderWidth = 1.5.dp,
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag(tag(item)),
            )
        }
    }
}

@Composable
private fun ingredientName(key: String) = stringResource(
    when (key) {
        Ingredient.TIRZEPATIDE.name -> R.string.medx_ing_tirz
        Ingredient.SEMAGLUTIDE.name -> R.string.medx_ing_sema
        else -> R.string.medx_ing_other
    },
)

@Composable
private fun scheduleName(schedule: MedSchedule) = stringResource(
    when (schedule) {
        MedSchedule.WEEKLY -> R.string.med_form_WEEKLY
        MedSchedule.DAILY -> R.string.med_form_DAILY
        MedSchedule.NONE -> R.string.med_form_NONE
    },
)

/** „2.5“ — the mg as he would type it (no trailing „.0“): the field's text. */
internal fun mgPlain(mg: Double): String =
    if (mg % 1.0 == 0.0) mg.toLong().toString() else mg.toBigDecimal().stripTrailingZeros().toPlainString()

/** The same, in an isolate, inside a sentence. */
internal fun mgText(mg: Double): String = isolate(mgPlain(mg))

private fun formTag(form: MedForm) = "med_form_form_${form.name}"

private fun scheduleTag(schedule: MedSchedule) = "med_form_sched_${schedule.name}"

fun ingredientTag(key: String) = "med_form_ing_${key.ifEmpty { "OTHER" }}"

private val INGREDIENTS = listOf(Ingredient.TIRZEPATIDE.name, Ingredient.SEMAGLUTIDE.name, "")
private val SUNDAY_FIRST = listOf(7, 1, 2, 3, 4, 5, 6)
private const val DEFAULT_TIME = 9 * 60
private const val LAST_STEP = 3

const val MED_FORM_TAG = "med_form"
const val MED_FORM_STEP_TAG = "med_form_step"
const val MED_FORM_NAME_TAG = "med_form_name"
const val MED_FORM_DOSE_TAG = "med_form_dose"
const val MED_FORM_MG_TAG = "med_form_mg"
const val MED_FORM_INSTRUCTIONS_TAG = "med_form_instructions"
const val MED_FORM_LEAFLET_TAG = "med_form_leaflet"
const val MED_FORM_TIME_TAG = "med_form_time"
const val MED_FORM_REMINDER_TAG = "med_form_reminder"
const val MED_FORM_EVE_TAG = "med_form_eve"
const val MED_FORM_EVE_TIME_TAG = "med_form_eve_time"
const val MED_FORM_SUPPLY_TAG = "med_form_supply"
const val MED_FORM_SUPPLY_PER_TAG = "med_form_supply_per"
const val MED_FORM_SUPPLY_NOW_TAG = "med_form_supply_now"
const val MED_FORM_PLAN_LINE_TAG = "med_form_plan_line"
const val MED_FORM_NEXT_TAG = "med_form_next"
const val MED_FORM_BACK_TAG = "med_form_back"
const val MED_FORM_SAVE_TAG = "med_form_save"
const val MED_BACKFILL_YES_TAG = "med_backfill_yes"
const val MED_BACKFILL_NO_TAG = "med_backfill_no"
