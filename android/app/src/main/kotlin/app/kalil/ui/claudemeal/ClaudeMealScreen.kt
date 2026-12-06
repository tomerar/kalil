package app.kalil.ui.claudemeal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.claude.ClaudeApp
import app.kalil.core.claude.ClaudeUpdate
import app.kalil.ui.add.ReviewProposalScreen
import app.kalil.ui.components.formatNumber

@Composable
fun ClaudeMealRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    /** 007 A-23: manual entry for the review's meal and day. */
    onManual: (app.kalil.core.model.MealSlot?, String?) -> Unit,
    viewModel: ClaudeMealViewModel = hiltViewModel(),
    /** D4-03: "Open it" — Today's edit sheet on the meal it was already added as. */
    onOpenMeal: (String) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val oil = stringResource(R.string.review_oil_item)
    // 006 A-16: a swapped bank food is named in the language on screen
    val hebrew = app.kalil.i18n.AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == app.kalil.i18n.AppLanguage.HEBREW
    androidx.compose.runtime.LaunchedEffect(hebrew) { viewModel.setHebrew(hebrew) }
    val context = LocalContext.current
    ClaudeMealScreen(
        state = state,
        actions = ClaudeMealActions(
            onBack = onBack,
            onManual = {
                val (slot, day) = viewModel.manualTarget()
                onManual(slot, day)
            },
            onOpenClaude = { ClaudeApp.open(context) },
            onAddAnyway = viewModel::addAnyway,
            onEatenNow = viewModel::eatenNow,
            onGrams = viewModel::changeGrams,
            onRemove = viewModel::remove,
            onUpdate = viewModel::update,
            onAdd = viewModel::add,
            suggest = { q -> viewModel.suggestions(q) },
            onSwap = { i, ref, item -> viewModel.swap(i, ref, item) },
            sourceOf = { s -> viewModel.sourceOf(s) },
            onUnswap = { viewModel.unswap(it) },
            onHiddenFat = viewModel::hiddenFat,
            onSlot = viewModel::slot,
            onConfirm = { viewModel.confirm(oil) },
            onFinished = onDone,
            onChoose = viewModel::choose,
            onLinkDrinks = viewModel::linkDrinks,
            onOpenExisting = state.existingEntryId?.let { id -> { onOpenMeal(id) } },
            onCompletePending = viewModel::completePending,
        ),
    )
}

data class ClaudeMealActions(
    val onBack: () -> Unit = {},
    val onManual: () -> Unit = {},
    val onOpenClaude: () -> Unit = {},
    val onAddAnyway: () -> Unit = {},
    val onEatenNow: () -> Unit = {},
    val onGrams: (Int, Double) -> Unit = { _, _ -> },
    val onRemove: (Int) -> Unit = {},
    val onUpdate: (Int, app.kalil.core.food.NutritionItem) -> Unit = { _, _ -> },
    val onAdd: (app.kalil.core.food.NutritionItem) -> Unit = {},
    /** 007 T529: the item editor's suggestions and its swap / undo (A-18). */
    val suggest: (suspend (String) -> List<app.kalil.food.Suggestion>)? = null,
    val onSwap: (Int, app.kalil.ui.add.ItemPickRef, app.kalil.core.food.NutritionItem) -> Unit = { _, _, _ -> },
    /** R4: a pick's source line (USDA / MoH / his). */
    val sourceOf: (suspend (app.kalil.food.Suggestion) -> app.kalil.ui.components.ItemSource)? = null,
    val onUnswap: (Int) -> Unit = {},
    val onHiddenFat: (app.kalil.core.food.HiddenFat) -> Unit = {},
    val onSlot: (app.kalil.core.model.MealSlot) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onFinished: () -> Unit = {},
    /** T420b (G10): Replace / add as new / keep mine. */
    val onChoose: (ClaudeUpdate.Action) -> Unit = {},
    /** G13 "לקשר?": link his hand-logged drink, or log this one as another drink. */
    val onLinkDrinks: (Boolean) -> Unit = {},
    /** D4-03 (G9): "Open it" on the already-added screen; null = the earlier meal isn't known (no button). */
    val onOpenExisting: (() -> Unit)? = null,
    /** 008 FR-E28: „זו התמונה מ-13:10 — השלם אותה“ on / off. */
    val onCompletePending: (Boolean) -> Unit = {},
)

/** 003 T351 "ארוחה מ-Claude": the review (same screen as a photo review), or what went wrong and what to do. */
@Composable
fun ClaudeMealScreen(state: ClaudeMealUiState, actions: ClaudeMealActions) {
    when {
        state.loading -> Unit // parsing is local and instant — no spinner
        state.problem != null -> ProblemScreen(state.problem, actions)
        else -> ReviewProposalScreen(
            state = state.review,
            onBack = actions.onBack,
            onGrams = actions.onGrams,
            onRemove = actions.onRemove,
            onHiddenFat = actions.onHiddenFat,
            onSlot = actions.onSlot,
            onManual = actions.onManual,
            onConfirm = actions.onConfirm,
            onFinished = actions.onFinished,
            onUpdate = actions.onUpdate,
            onAdd = actions.onAdd,
            suggest = actions.suggest,
            onSwap = actions.onSwap,
            onUnswap = actions.onUnswap,
            sourceOf = actions.sourceOf,
            title = R.string.claude_meal_title,
            header = {
                state.round?.let { Line(stringResource(R.string.claude_round_progress, it.index, it.total)) }
                Header(state, actions.onEatenNow)
                state.completes?.let { CompleteOffer(it, actions.onCompletePending) }
                state.update?.let { UpdateChoice(it, state.review.totalKcal, actions.onChoose) }
                DrinkLink(state, actions.onLinkDrinks)
            },
            confirmText = when (state.update?.choice) {
                ClaudeUpdate.Action.REPLACE ->
                    stringResource(R.string.claude_update_confirm, formatNumber(state.review.totalKcal))
                ClaudeUpdate.Action.KEEP_MINE -> stringResource(R.string.claude_update_keep_confirm)
                else -> null
            },
        )
    }
}

/**
 * T420b (G10): the meal this correction updates — a one-line kcal diff (naming its day when it is another one) and the
 * choice, its default first; both are radio rows so TalkBack reads which is on.
 */
@Composable
private fun UpdateChoice(u: ClaudeUpdateUi, kcalAfter: Int, onChoose: (ClaudeUpdate.Action) -> Unit) {
    val before = formatNumber(u.kcalBefore)
    val after = formatNumber(kcalAfter)
    // FT2-11: the "which meal" line already names the day — the diff says it only when that line is missing.
    val named = u.slot != null && u.day != null
    val diff = u.otherDay?.takeUnless { named }
        ?.let { stringResource(R.string.claude_update_diff_day, shortDate(it), before, after) }
        ?: stringResource(R.string.claude_update_diff, before, after)
    // FT-21: the meal it updates, by name — its meal, day and time.
    if (u.slot != null && u.day != null) {
        Line(
            stringResource(
                R.string.claude_update_which,
                stringResource(app.kalil.ui.today.slotName(u.slot)),
                shortDate(u.day),
                app.kalil.ui.components.ltr(u.time),
            ),
        )
    }
    Text(
        diff,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    val options = when (u.default) {
        ClaudeUpdate.Action.KEEP_MINE -> {
            Text(
                stringResource(R.string.claude_update_edited),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            listOf(
                ClaudeUpdate.Action.KEEP_MINE to stringResource(R.string.claude_update_keep_mine),
                ClaudeUpdate.Action.REPLACE to stringResource(R.string.claude_update_replace_mine),
            )
        }
        ClaudeUpdate.Action.REPLACE -> listOf(
            ClaudeUpdate.Action.REPLACE to stringResource(R.string.claude_update_replace),
            ClaudeUpdate.Action.ADD_NEW to stringResource(R.string.claude_update_add_new),
        )
        ClaudeUpdate.Action.ADD_NEW -> listOf(
            ClaudeUpdate.Action.ADD_NEW to stringResource(R.string.claude_update_add_new),
            ClaudeUpdate.Action.REPLACE to stringResource(R.string.claude_update_from, u.time),
        )
    }
    Choices(options, u.choice, onChoose)
}

/** G13 "כבר רשום בשתייה — לקשר?" (default: link), and DR-22's "water goes to your drinks". */
@Composable
private fun DrinkLink(state: ClaudeMealUiState, onLink: (Boolean) -> Unit) {
    if (state.waterOnly) Line(stringResource(R.string.claude_water_only))
    val code = state.drinkLinks.keys.firstOrNull() ?: return
    // FT-08: plain words — "You already logged coffee. Is this the same coffee?" — "Yes, the same coffee" / "No,
    // another coffee". Water, beer and "other" read as "drink" (Hebrew gender and number stay right).
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val name = stringResource(app.kalil.ui.today.drinkNameRes(code)).lowercase(locale)
    val named = app.kalil.core.food.DrinkCatalog.code(code) in NAMED_LINK
    val noun = if (named) name else stringResource(R.string.claude_drink_word)
    Line(stringResource(R.string.claude_drink_same, name, noun), MaterialTheme.colorScheme.onSurface)
    Choices(
        listOf(
            true to stringResource(R.string.claude_drink_same_yes, noun),
            false to stringResource(R.string.claude_drink_same_no, noun),
        ),
        state.linkDrinks,
        onLink,
    )
}

/** 008 FR-E28: the one pending photo of this meal and day — completed by this import unless he unticks it. */
@Composable
private fun CompleteOffer(offer: PendingOffer, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = offer.checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Checkbox(checked = offer.checked, onCheckedChange = null)
        Text(
            stringResource(R.string.claude_complete_pending, app.kalil.ui.components.ltr(offer.time)),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun Line(text: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** Radio rows (≥ 48 dp, selectable group) — readable at 200 % and announced as "selected / not selected". */
@Composable
private fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.selectableGroup().padding(horizontal = 8.dp)) {
        options.forEach { (value, label) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) })
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = value == selected, onClick = null)
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun shortDate(day: String): String = java.time.LocalDate.parse(day).format(
    java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
        .withLocale(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
)

@Composable
private fun Header(state: ClaudeMealUiState, onEatenNow: () -> Unit) {
    // T408: going to an earlier day — said first, with its date; Claude's clock time doesn't move it.
    val day = state.day?.let { d ->
        val date = java.time.LocalDate.parse(d).format(
            java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                .withLocale(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
        )
        stringResource(R.string.past_day_for, date)
    }
    val lines = listOfNotNull(
        day,
        state.eatenAtMinute?.takeIf { state.day == null }?.let {
            val hhmm = "%02d:%02d".format(it / MINUTES, it % MINUTES)
            stringResource(
                if (state.eatenYesterday) R.string.claude_meal_time_yesterday else R.string.claude_meal_time,
                hhmm,
            )
        },
        stringResource(R.string.claude_meal_fat_included).takeIf { state.fatIncluded },
        stringResource(R.string.claude_update_deleted).takeIf { state.earlierDeleted },
        state.droppedNames.takeIf { it.isNotEmpty() }?.let {
            stringResource(R.string.claude_meal_dropped_named, it.joinToString(", "))
        } ?: state.droppedCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.claude_meal_dropped, it, it) },
    )
    lines.forEach {
        Text(
            it,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    if (state.eatenAtMinute != null && state.day == null) {
        androidx.compose.material3.TextButton(
            onClick = onEatenNow,
            modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.claude_meal_time_now)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProblemScreen(problem: ClaudeMealProblem, actions: ClaudeMealActions) {
    val (title, copyBody) = copy(problem)
    // FT3-08: no meal to open (the Open button is hidden) - the body doesn't promise one.
    val body = if (problem == ClaudeMealProblem.ALREADY_ADDED && actions.onOpenExisting == null) {
        R.string.claude_problem_already_body_no_open
    } else {
        copyBody
    }
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.claude_meal_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 013 A-18: the import's problem screen (no numbers) — OOPS, decorative (the title says what went wrong).
            app.kalil.ui.components.KalilBubble(
                app.kalil.ui.components.BubbleKind.OOPS,
                app.kalil.ui.components.BubbleSize.MEDIUM,
            )
            Text(
                stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(body), style = MaterialTheme.typography.bodyLarge)
            val wide = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            when (problem) {
                ClaudeMealProblem.UNCHANGED -> Button(onClick = actions.onBack, modifier = wide) {
                    Text(stringResource(R.string.claude_meal_close))
                }
                ClaudeMealProblem.ALREADY_ADDED -> {
                    // D4-03 (G9): the meal he already has is one tap away — to fix it instead of adding it twice.
                    actions.onOpenExisting?.let { open ->
                        Button(onClick = open, modifier = wide) { Text(stringResource(R.string.claude_meal_open_it)) }
                    }
                    OutlinedButton(onClick = actions.onAddAnyway, modifier = wide) {
                        Text(stringResource(R.string.claude_meal_add_again))
                    }
                    OutlinedButton(onClick = actions.onBack, modifier = wide) {
                        Text(stringResource(R.string.claude_meal_close))
                    }
                }
                ClaudeMealProblem.NEWER_VERSION -> {
                    // C-05: the update itself is one tap away.
                    Button(onClick = { ClaudeApp.openUpdate(context) }, modifier = wide) {
                        Text(stringResource(R.string.claude_update_kalil))
                    }
                    OutlinedButton(onClick = actions.onManual, modifier = wide) {
                        Text(stringResource(R.string.review_manual))
                    }
                }
                else -> {
                    Button(onClick = actions.onOpenClaude, modifier = wide) {
                        Text(stringResource(R.string.claude_open))
                    }
                    OutlinedButton(onClick = actions.onManual, modifier = wide) {
                        Text(stringResource(R.string.review_manual))
                    }
                    // T460d (Goldfish #6): no block may mean Claude never got the instructions — copy them again.
                    if (problem == ClaudeMealProblem.NO_BLOCK) CopyInstructionsButton(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private fun copy(p: ClaudeMealProblem): Pair<Int, Int> = when (p) {
    ClaudeMealProblem.NOTHING -> R.string.claude_problem_nothing to R.string.claude_problem_nothing_body
    ClaudeMealProblem.NO_BLOCK -> R.string.claude_problem_no_block to R.string.claude_problem_no_block_body
    ClaudeMealProblem.LINK_ONLY -> R.string.claude_problem_link to R.string.claude_problem_link_body
    ClaudeMealProblem.CUT_OFF -> R.string.claude_problem_cut_off to R.string.claude_problem_cut_off_body
    ClaudeMealProblem.NO_ITEMS -> R.string.claude_problem_no_items to R.string.claude_problem_no_items_body
    ClaudeMealProblem.NEWER_VERSION -> R.string.claude_problem_newer to R.string.claude_problem_newer_body
    ClaudeMealProblem.ALREADY_ADDED -> R.string.claude_problem_already to R.string.claude_problem_already_body
    ClaudeMealProblem.UNCHANGED -> R.string.claude_problem_unchanged to R.string.claude_problem_unchanged_body
}

private const val MINUTES = 60

/** FT-08: drinks whose own name reads right in "זה אותו …?" (masculine singular); the rest say "משקה" (drink). */
private val NAMED_LINK = setOf("coffee", "coffee_milk", "tea", "milk", "juice", "soda", "diet_soda")
