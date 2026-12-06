package app.kalil.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.DropReason
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.search.FoodSearch
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.DayClock
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.MyFoods
import app.kalil.food.SaveShape
import app.kalil.food.UndoEvents
import app.kalil.ui.add.AddFoodViewModel
import app.kalil.ui.components.macrosAboveMax
import app.kalil.ui.components.typedDecimal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject

/** What the form edits: a food (per 100 g / per portion), a recipe (T415) or a saved meal. */
enum class MyFoodKind { FOOD, RECIPE, MEAL }

@Serializable
data class PortionForm(val name: String = "", val grams: String = "")

/** One ingredient (recipe) or part (meal). [per100] set = picked from My foods: its values follow the grams. */
@Serializable
data class PartForm(
    val name: String = "",
    val grams: String = "",
    val kcal: String = "",
    val protein: String = "",
    val carbs: String = "",
    val fat: String = "",
    val per100: List<Double>? = null,
)

/** The form as typed (text fields; "," is a decimal separator). Kept in the saved state (process death). */
@Serializable
data class MyFoodForm(
    val kind: MyFoodKind = MyFoodKind.FOOD,
    val name: String = "",
    /** G23: per 100 g by default. */
    val per100: Boolean = true,
    val servingGrams: String = "",
    // Label order (Israeli label): energy, protein, carbohydrates, fat.
    val kcal: String = "",
    val protein: String = "",
    val carbs: String = "",
    val fat: String = "",
    val portions: List<PortionForm> = emptyList(),
    val parts: List<PartForm> = emptyList(),
    val cookedGrams: String = "",
    val favorite: Boolean = false,
    /** T413: created from a package label — kept, and the food is logged right after saving. */
    val barcode: String? = null,
    val eatenGrams: String = "100",
)

/** The first thing wrong with the form, for the one message under it (re-audit R-03 style). */
enum class FormProblem {
    NAME,
    KCAL,
    MACROS,

    /** F1-24b: a part's protein, carbs or fat above [NutritionValidator.MAX_MACRO_G]. */
    MACROS_MAX,
    WEIGHT,
    BARCODE_WEIGHT,
    PORTIONS,
    PARTS,
    COOKED,
    EATEN,
    GONE,
}

data class MyFoodEditUiState(
    val form: MyFoodForm = MyFoodForm(),
    /** Editing an existing food (not a copy). */
    val editing: Boolean = false,
    val problem: FormProblem? = null,
    val badPortions: Set<Int> = emptySet(),
    val badParts: Set<Int> = emptySet(),
    /** kcal and macros disagree — a gentle note, saving still allowed. */
    val mismatch: Boolean = false,
    /** Recipe: the whole pot and per 100 g; meal: the total. */
    val total: Nutrients? = null,
    val totalPer100: Nutrients? = null,
    val query: String = "",
    val suggestions: List<LibraryFoodEntity> = emptyList(),
    /** 007 A-17: the part whose name field shows the suggestions (-1 = the list is for an appended part). */
    val suggestFor: Int = -1,
    val slot: MealSlot? = null,
    val rejects: Int = 0,
    val saving: Boolean = false,
    val done: Boolean = false,
    /** T413: the new food was logged too (→ Today with its Undo). */
    val logged: Boolean = false,
    /** 007 FR-M11/M12 (review R5): a new food whose name is taken waits for „שמור כחדש / ביטול“ (nothing written). */
    val clash: ClashPrompt? = null,
    /** 006 T507/T509 (A-24): where this food's values come from — the bank's source, or "הערכים שלך" after his edit. */
    val source: FoodValuesSource? = null,
)

/** 006 A-24: a promoted bank food's source line in its form. */
enum class FoodValuesSource { MOH, USDA, YOURS }

/**
 * 006 A-24 / FR-B11: where [f]'s values come from — null when it isn't from the bank; "הערכים שלך" once he edited it
 * (OWNER); else its bank food's source ([linked], MOH when unknown). The form and Add food's amount step share it.
 */
fun valuesSource(f: LibraryFoodEntity, linked: app.kalil.core.food.bank.BankFood?): FoodValuesSource? = when {
    MyFoods.bankLink(f) == null -> null
    f.origin == app.kalil.core.model.FoodOrigin.OWNER -> FoodValuesSource.YOURS
    linked?.usda == true -> FoodValuesSource.USDA
    else -> FoodValuesSource.MOH
}

/**
 * T412 create/edit form (US-L5, G23), T413 create from the label (barcode only, G30), T415 recipes (ingredients +
 * total cooked weight). Nothing is written before Save; Duplicate & edit saves a new food.
 */
@Suppress("TooManyFunctions") // one form, three kinds
@HiltViewModel
class MyFoodEditViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val library: LibraryRepository,
        private val undo: UndoEvents,
        /** 006 A-6: the ingredient picker also finds bank foods (copied by value); none = his foods only (tests). */
        private val bank: app.kalil.food.FoodBank? = null,
    ) : ViewModel() {
        private val id: String? = handle.get<String>("id")
        private val copy: Boolean = handle.get<Boolean>("copy") == true
        private val entryId: String = handle.get<String>(ENTRY_ID) ?: DayClock.newId().also { handle[ENTRY_ID] = it }
        private val _state = MutableStateFlow(
            MyFoodEditUiState(
                form = MyFoodForm(
                    kind = handle.get<String>("kind")?.let { k -> MyFoodKind.entries.firstOrNull { it.name == k } }
                        ?: MyFoodKind.FOOD,
                    barcode = handle.get<String>("barcode"),
                ),
                editing = id != null && !copy,
                slot = handle.get<String>("slot")?.let { s -> MealSlot.entries.firstOrNull { it.name == s } },
                // R5: the open clash question survives process death (nothing was written)
                clash = handle.get<String>(CLASH)?.let {
                    runCatching { json.decodeFromString<ClashPrompt>(it) }.getOrNull()
                },
            ),
        )
        val state: StateFlow<MyFoodEditUiState> = _state.asStateFlow()
        private var started = false

        init {
            // 007 A-11: "save and log" goes to an explicit meal (the clock's when none was given).
            viewModelScope.launch {
                if (_state.value.slot == null) {
                    val s = runCatching { library.preselect(null) }.getOrNull()
                    if (s != null) _state.update { if (it.slot == null) it.copy(slot = s) else it }
                }
            }
        }

        /**
         * Loads the food to edit or copy, once. [copyName] names a copy ("Rice (copy)", from resources). A form
         * restored after process death is kept as typed.
         */
        fun start(copyName: (String) -> String = { it }) = viewModelScope.launch {
            if (started) return@launch
            started = true
            id?.takeIf { !copy }?.let { library.get(it) }?.let { f -> _state.update { it.copy(source = sourceOf(f)) } }
            handle.get<String>(FORM)?.let { saved ->
                runCatching { json.decodeFromString<MyFoodForm>(saved) }.getOrNull()?.let { set(it) }
                return@launch
            }
            val f = id?.let { library.get(it) } ?: return@launch
            val form = formOf(f)
            set(if (copy) form.copy(name = copyName(form.name)) else form)
        }

        private var hebrew = false

        /** 006 A-16: the language on screen (the route sets it, as Add food's) — the name a bank ingredient gets. */
        fun setHebrew(on: Boolean) {
            hebrew = on
        }

        fun edit(change: MyFoodForm.() -> MyFoodForm) = set(_state.value.form.change(), clear = true)

        fun onSlot(s: MealSlot?) = _state.update { it.copy(slot = s) }

        fun addPortion() = edit { copy(portions = portions + PortionForm()) }

        fun removePortion(i: Int) = edit { copy(portions = portions.filterIndexed { j, _ -> j != i }) }

        fun addPart() = edit { copy(parts = parts + PartForm()) }

        fun removePart(i: Int) = edit { copy(parts = parts.filterIndexed { j, _ -> j != i }) }

        /** A part's grams changed: a part picked from My foods rescales its values (via its per-100 g values). */
        fun onPart(i: Int, part: PartForm) = edit {
            val p = part.per100?.let { per100 ->
                val g = part.grams.num()
                if (g == null || g <= 0) {
                    part
                } else {
                    // kcal, protein, carbs, fat for these grams
                    val v = per100.map { fmt(it * g / HUNDRED) }
                    part.copy(kcal = v.first(), protein = v[1], carbs = v[2], fat = v.last())
                }
            } ?: part
            copy(parts = parts.toMutableList().also { it[i] = p })
        }

        /** 006 A-24: a promoted food shows the bank's source; once he edits it (OWNER), "הערכים שלך". */
        private suspend fun sourceOf(f: LibraryFoodEntity): FoodValuesSource? =
            MyFoods.bankLink(f)?.let { valuesSource(f, bank?.byId(it)) }

        /**
         * "Add from My foods": search while typing — the one [FoodSearch] (A-6) over his foods (no recipes) and the
         * bank; a bank food is added by value (its transient definition), never promoted.
         */
        fun onQuery(q: String) = viewModelScope.launch {
            _state.update { it.copy(query = q) }
            val found = if (q.isBlank()) {
                emptyList()
            } else {
                val p = picker.filterNotNull().first()
                val he = hebrew
                withContext(Dispatchers.Default) {
                    val r = p.index.search(q, System.currentTimeMillis())
                    r.yours.mapNotNull { p.byId[it] } + r.bank.map { app.kalil.food.BankFoods.transient(it, he) }
                }
            }
            _state.update { if (it.query == q) it.copy(suggestions = found.take(SUGGESTIONS)) else it }
        }

        private class Picker(val byId: Map<String, LibraryFoodEntity>, val index: FoodSearch)

        /** A-6 (T511): the picker's index, built off the main thread once per library change — not per key. */
        @OptIn(ExperimentalCoroutinesApi::class)
        private val picker = kotlinx.coroutines.flow.combine(
            library.observeMyFoods(),
            kotlinx.coroutines.flow.flow { emit(bank?.foods().orEmpty()) },
        ) { all, foods -> all.filter { it.totalGrams == null } to foods }
            .mapLatest { (mine, foods) ->
                withContext(Dispatchers.Default) {
                    Picker(mine.associateBy { it.id }, FoodSearch(mine.map(AddFoodViewModel::searchFood), foods))
                }
            }.stateIn(viewModelScope, SharingStarted.Lazily, null)

        /**
         * 007 A-17 (P11): a part's name field is the ingredient picker — typing searches like Add food (the same
         * [onQuery]); a pick fills that part by value ([pickInto]), never a link or a promotion (006 A-6).
         */
        fun onPartName(i: Int, part: PartForm) {
            onPart(i, part)
            _state.update { it.copy(suggestFor = i) }
            onQuery(part.name)
        }

        /** A-17: [f] fills part [i] by value at its usual weight. */
        fun pickInto(i: Int, f: LibraryFoodEntity) {
            val part = partOf(f) ?: return
            _state.update { it.copy(query = "", suggestions = emptyList(), suggestFor = -1) }
            edit { copy(parts = parts.toMutableList().also { if (i in it.indices) it[i] = part else it += part }) }
        }

        /** Adds a My food as an ingredient at its usual weight (100 g when it has none). */
        fun pick(f: LibraryFoodEntity) {
            val part = partOf(f) ?: return
            _state.update { it.copy(query = "", suggestions = emptyList()) }
            edit { copy(parts = parts + part) }
        }

        private fun partOf(f: LibraryFoodEntity): PartForm? {
            val def = MyFoods.definition(f)
            val per100 = def.per100g()
            val item = (MyFoods.usual(f).let { MyFoods.item(def, it) }?.takeIf { it.grams != null })
                ?: def.forGrams(HUNDRED)
                ?: def.forServings(1.0)
            val part = item?.let {
                PartForm(
                    it.name,
                    it.grams?.let(::fmt).orEmpty(),
                    fmt(it.kcal),
                    fmt(it.proteinG),
                    fmt(it.carbsG),
                    fmt(it.fatG),
                    per100?.let { v -> listOf(v.kcal, v.proteinG, v.carbsG, v.fatG) },
                )
            }
            return part
        }

        fun save() = save(asNew = false)

        /**
         * FR-M12 (review R5): the clash answer. The form is a whole definition, so a new food is never written over
         * another — „שמור כחדש“ saves it under the first free " (n)"; to change the existing food he edits that one.
         */
        fun onClash(answer: ClashAnswer) {
            _state.value.clash ?: return
            setClash(null)
            if (answer == ClashAnswer.NEW) save(asNew = true)
        }

        private fun setClash(p: ClashPrompt?) {
            handle[CLASH] = p?.let { json.encodeToString(it) }
            _state.update { it.copy(clash = p) }
        }

        private fun save(asNew: Boolean) = viewModelScope.launch {
            val s = _state.value
            if (s.saving || s.done || s.clash != null) return@launch // a double tap saves once (SM-F-05)
            val problem = problems(s.form)
            if (problem.first != null) {
                _state.update {
                    it.copy(
                        problem = problem.first,
                        badPortions = problem.second,
                        badParts = problem.third,
                        rejects = it.rejects + 1,
                    )
                }
                return@launch
            }
            // FR-M11/M12 (A-9): My foods „חדש“ meets a taken name like every other save — it asks first
            // F1-25: the row this form already saved (its log met a closed day) is his own — never a clash with it
            val clash = if ((id == null || copy) && savedId() == null) {
                library.clash(s.form.name, SaveShape.ITEM)
            } else {
                null
            }
            if (clash != null && !asNew) {
                setClash(ClashPrompt(clash.row.name, canUpdate = false, rowId = clash.row.id))
                return@launch
            }
            _state.update { it.copy(saving = true) }
            try {
                withContext(NonCancellable) { persist(s, asNew) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }

        private suspend fun persist(s: MyFoodEditUiState, asNew: Boolean) {
            val f = s.form
            val target = savedId() ?: id.takeUnless { copy }
            val saved = when (f.kind) {
                MyFoodKind.FOOD ->
                    library.saveFood(MyFoodDraft(definition(f)!!, target, f.barcode, f.favorite), asNew)
                MyFoodKind.RECIPE ->
                    library.saveRecipe(target, f.name, components(f), f.cookedGrams.num()!!, f.favorite, asNew)
                MyFoodKind.MEAL -> library.saveMeal(f.name, components(f), target, f.favorite, asNew)
            }
            if (saved == null) {
                _state.update { it.copy(problem = FormProblem.GONE, rejects = it.rejects + 1) }
                return
            }
            handle.remove<String>(FORM)
            // F1-25 (H3-9): saved once — a second Save (its log met a closed day) updates and logs this row.
            if (f.barcode != null) handle[SAVED_ID] = saved.id
            // T413: a food made from the label is what he is eating now — log it.
            val logged = if (f.barcode != null) {
                try {
                    logLabel(saved.id, f, s)
                } catch (e: app.kalil.data.journal.DayClosedException) {
                    // F1-20 (D-94): once reopened, this same log runs here and the form closes.
                    library.dayLockAsks.instead(e) {
                        val again = logLabel(saved.id, f, s)
                        _state.update { it.copy(done = true, logged = again) }
                    }
                    throw e
                }
            } else {
                false
            }
            _state.update { it.copy(done = true, logged = logged) }
        }

        private fun savedId(): String? = handle.get<String>(SAVED_ID)

        private suspend fun logLabel(foodId: String, f: MyFoodForm, s: MyFoodEditUiState): Boolean {
            val day = handle.get<String>("day") // F1-12: the scan's day (an earlier day from Add food)
            return library.logMyFood(foodId, FoodAmount.Grams(f.eatenGrams.num()!!), s.slot, entryId, day = day)
                ?.also(undo::emit) != null
        }

        /** Name, values, weights, portions / parts; the first problem plus the bad rows. */
        internal fun problems(f: MyFoodForm): Triple<FormProblem?, Set<Int>, Set<Int>> {
            if (f.name.isBlank()) return Triple(FormProblem.NAME, emptySet(), emptySet())
            return when (f.kind) {
                MyFoodKind.FOOD -> foodProblems(f)
                else -> partProblems(f)
            }
        }

        private fun foodProblems(f: MyFoodForm): Triple<FormProblem?, Set<Int>, Set<Int>> {
            val def = definition(f) ?: return Triple(numberProblem(f), emptySet(), emptySet())
            val check = def.check()
            val bad = f.portions.indices.filter { i ->
                val p = f.portions[i]
                p.grams.num() == null || def.portions.getOrNull(i)?.let { it in check.badPortions } != false
            }.toSet()
            val problem = when {
                check.drop == DropReason.GRAMS_OUT_OF_RANGE -> FormProblem.WEIGHT
                check.drop != null -> FormProblem.KCAL
                bad.isNotEmpty() -> FormProblem.PORTIONS
                f.barcode != null -> labelProblem(f, def)
                else -> null
            }
            return Triple(problem, bad, emptySet())
        }

        /** T413: a label food needs a weight (shown per 100 g on the next scan) and how much he ate. */
        private fun labelProblem(f: MyFoodForm, def: FoodDefinition): FormProblem? {
            val eaten = f.eatenGrams.num()
            return when {
                def.referenceGrams == null -> FormProblem.BARCODE_WEIGHT
                eaten == null || eaten <= 0 || eaten > NutritionValidator.MAX_GRAMS_PER_ITEM -> FormProblem.EATEN
                else -> null
            }
        }

        private fun numberProblem(f: MyFoodForm): FormProblem {
            val kcal = f.kcal.num()
            val macrosBad = listOf(f.protein, f.carbs, f.fat).any { it.isNotBlank() && (it.num() ?: -1.0) < 0 }
            return when {
                kcal == null || kcal < 0 -> FormProblem.KCAL
                macrosBad -> FormProblem.MACROS
                else -> FormProblem.WEIGHT
            }
        }

        private fun partProblems(f: MyFoodForm): Triple<FormProblem?, Set<Int>, Set<Int>> {
            val bad = f.parts.indices.filter { part(f.parts[it]) == null }.toSet()
            val cooked = f.cookedGrams.num()
            val problem = when {
                bad.any { i -> f.parts[i].let { macrosAboveMax(it.protein, it.carbs, it.fat) } } ->
                    FormProblem.MACROS_MAX
                f.parts.isEmpty() || bad.isNotEmpty() -> FormProblem.PARTS
                f.kind == MyFoodKind.RECIPE && (cooked == null || cooked <= 0 || cooked > MAX_POT_GRAMS) ->
                    FormProblem.COOKED
                else -> null
            }
            return Triple(problem, emptySet(), bad)
        }

        private fun set(form: MyFoodForm, clear: Boolean = false) {
            handle[FORM] = json.encodeToString(form)
            _state.update {
                val totals = totals(form)
                it.copy(
                    form = form,
                    mismatch = form.kind == MyFoodKind.FOOD && definition(form)?.check()?.macroMismatch == true,
                    total = totals?.first,
                    totalPer100 = totals?.second,
                    problem = if (clear) null else it.problem,
                    badPortions = if (clear) emptySet() else it.badPortions,
                    badParts = if (clear) emptySet() else it.badParts,
                )
            }
        }

        private fun totals(f: MyFoodForm): Pair<Nutrients, Nutrients?>? {
            if (f.kind == MyFoodKind.FOOD) return null
            val parts = f.parts.mapNotNull(::part).takeIf { it.isNotEmpty() } ?: return null
            val sum = parts.fold(Nutrients.ZERO) { acc, p -> acc + Nutrients(p.kcal, p.proteinG, p.carbsG, p.fatG) }
            val cooked = f.cookedGrams.num()?.takeIf { f.kind == MyFoodKind.RECIPE && it > 0 }
            val per100 = cooked?.let { sum * (HUNDRED / it) }
            return sum to per100
        }

        private fun components(f: MyFoodForm) = f.parts.mapNotNull(::part)

        private fun part(p: PartForm): LibraryComponent? {
            val kcal = p.kcal.num() ?: return null
            val grams = p.grams.takeIf { it.isNotBlank() }?.let { it.num() ?: return null }
            val macros = listOf(p.protein, p.carbs, p.fat).map { if (it.isBlank()) 0.0 else it.num() ?: return null }
            val ok = p.name.isNotBlank() &&
                kcal in 0.0..NutritionValidator.MAX_KCAL_PER_ITEM &&
                macros.all { it in 0.0..NutritionValidator.MAX_MACRO_G } &&
                (grams == null || grams in 0.0..NutritionValidator.MAX_GRAMS_PER_ITEM)
            return if (ok) LibraryComponent(p.name.trim(), grams, kcal, macros[0], macros[1], macros[2]) else null
        }

        /** The typed food as a `:core` definition; null while a number is missing or not a number. */
        private fun definition(f: MyFoodForm): FoodDefinition? {
            val kcal = f.kcal.num() ?: return null
            val macros = listOf(f.protein, f.carbs, f.fat).map { if (it.isBlank()) 0.0 else it.num() ?: return null }
            if (kcal < 0 || macros.any { it < 0 }) return null
            val serving =
                if (f.per100) HUNDRED else f.servingGrams.takeIf { it.isNotBlank() }?.let { it.num() ?: -1.0 }
            val portions = f.portions.map { NamedPortion(it.name.trim(), it.grams.num() ?: 0.0) }
            return FoodDefinition(
                f.name.trim(),
                if (f.per100) FoodBasis.PER_100G else FoodBasis.PER_SERVING,
                serving,
                Nutrients(kcal, macros[0], macros[1], macros[2]),
                portions,
            )
        }

        private fun formOf(f: LibraryFoodEntity): MyFoodForm {
            val def = MyFoods.definition(f)
            val kind = when {
                f.totalGrams != null -> MyFoodKind.RECIPE
                f.isMeal -> MyFoodKind.MEAL
                else -> MyFoodKind.FOOD
            }
            val parts = library.components(f).map {
                PartForm(
                    it.name,
                    it.grams?.let(::fmt).orEmpty(),
                    fmt(it.kcal),
                    fmt(it.proteinG),
                    fmt(it.carbsG),
                    fmt(it.fatG),
                )
            }
            return MyFoodForm(
                kind = kind,
                name = f.name,
                per100 = def.basis == FoodBasis.PER_100G,
                servingGrams = f.servingGrams?.takeIf { def.basis == FoodBasis.PER_SERVING }?.let(::fmt).orEmpty(),
                kcal = fmt(f.kcalPerServing),
                protein = fmt(f.proteinG),
                carbs = fmt(f.carbsG),
                fat = fmt(f.fatG),
                portions = def.portions.map { PortionForm(it.name, fmt(it.grams)) },
                parts = parts,
                cookedGrams = f.totalGrams?.let(::fmt).orEmpty(),
                favorite = f.favorite,
                // The form's barcode means "made from the label now, log it" (T413); editing keeps the row's barcode.
                barcode = null,
            )
        }

        private fun String.num(): Double? = typedDecimal(this).toDoubleOrNull()?.takeIf { it.isFinite() }

        private fun fmt(x: Double): String = AmountDraft.fmt(x)

        private companion object {
            const val FORM = "my_food_form"
            const val CLASH = "my_food_clash"
            const val SAVED_ID = "my_food_saved_id"
            const val ENTRY_ID = "new_entry_id"
            const val HUNDRED = 100.0
            const val SUGGESTIONS = 5

            /** A big pot: 10 kg cooked. */
            const val MAX_POT_GRAMS = 10_000.0
            val json = Json { ignoreUnknownKeys = true }
        }
    }
