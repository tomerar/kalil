package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.NutritionValidator
import app.kalil.core.model.Language
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.ProfileDao
import app.kalil.data.repo.DayClock
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvents
import app.kalil.food.barcode.BarcodeScanner
import app.kalil.food.barcode.LookupResult
import app.kalil.food.barcode.OpenFoodFacts
import app.kalil.ui.components.typedDecimal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

enum class BarcodePhase { READY, SCANNING, FOUND, NOT_FOUND, NO_BARCODE, OFFLINE, CAMERA_OFF }

/** [grams] etc. are text as typed. Values per 100 g. */
data class BarcodeUiState(
    val phase: BarcodePhase = BarcodePhase.READY,
    val barcode: String? = null,
    val name: String = "",
    val kcal100: String = "",
    val protein100: String = "",
    val carbs100: String = "",
    val fat100: String = "",
    val servingGrams: Double? = null,
    val grams: String = "100",
    val done: Boolean = false,
    val invalid: Boolean = false,
    /** F1-24 (FR-L53): the amount's kcal is above the per-item cap ([NutritionValidator.MAX_KCAL_PER_ITEM]). */
    val overCap: Boolean = false,
    val saving: Boolean = false,
    /** T407 (L5): the meal it goes to — the slot picker; null = by the time. */
    val slot: MealSlot? = null,
    /** T408: an earlier day it goes to (yyyy-MM-dd), from Today's ‹ day ›; null = now. */
    val day: String? = null,
    /** 007 FR-M23: the meal came from an earlier screen (Add food, a meal "+") — shown as „לארוחת X ▾“. */
    val slotGiven: Boolean = false,
    /** 007 A-19: the product is already his row — logged as that row (`logAmount(row.id)`), never saved again. */
    val libraryId: String? = null,
    /** 007 FR-M24: where the values come from — his row („מקור: ברקוד“) or Open Food Facts. */
    val fromOff: Boolean = false,
)

@HiltViewModel
class BarcodeViewModel
    @Inject
    constructor(
        handle: SavedStateHandle,
        private val photos: PhotoStore,
        private val scanner: BarcodeScanner,
        private val off: OpenFoodFacts,
        private val library: LibraryRepository,
        private val profiles: ProfileDao,
        private val undo: UndoEvents,
    ) : ViewModel() {
        /** One log per scan screen: its id is made once and kept in the saved state (SM-F-05, SM-F-09). */
        private val entryId: String = handle.get<String>(ENTRY_ID) ?: DayClock.newId().also { handle[ENTRY_ID] = it }
        private val _state = MutableStateFlow(
            BarcodeUiState(
                slot = handle.get<String>("slot")?.let { s -> MealSlot.entries.firstOrNull { it.name == s } },
                day = handle.get<String>("day"),
                slotGiven = handle.get<String>("slot") != null,
            ),
        )
        val state: StateFlow<BarcodeUiState> = _state.asStateFlow()

        init {
            // 007 A-11: the picker opens on an explicit meal (the clock's, or OTHER on an earlier day).
            viewModelScope.launch {
                if (_state.value.slot == null) {
                    val s = runCatching { library.preselect(null, _state.value.day) }.getOrNull()
                    if (s != null) _state.update { if (it.slot == null) it.copy(slot = s) else it }
                }
            }
        }

        fun target() = photos.newCaptureTarget()

        /** 003 U-D-16: the live scanner read a code (null = it found none) — same lookup as a photo. */
        fun codeScanned(code: String?) = viewModelScope.launch {
            if (code.isNullOrBlank()) {
                _state.update { it.copy(phase = BarcodePhase.NO_BARCODE) }
                return@launch
            }
            _state.update { it.copy(phase = BarcodePhase.SCANNING) }
            lookup(code)
        }

        fun photoTaken(file: File) = viewModelScope.launch {
            _state.update { it.copy(phase = BarcodePhase.SCANNING) }
            val code = scanner.read(file)
            file.delete() // barcode photos are not kept
            if (code == null) {
                _state.update { it.copy(phase = BarcodePhase.NO_BARCODE) }
                return@launch
            }
            lookup(code)
        }

        private suspend fun lookup(code: String) {
            library.byBarcode(code)?.let { f ->
                // G23: per 100 g whatever the food's basis (a label food may be per portion of known weight).
                val v = app.kalil.food.MyFoods.definition(f).per100g()
                    ?: app.kalil.core.food.Nutrients(f.kcalPerServing, f.proteinG, f.carbsG, f.fatG)
                _state.update {
                    it.copy(
                        phase = BarcodePhase.FOUND,
                        barcode = code,
                        name = f.name,
                        kcal100 = v.kcal.fmt(),
                        protein100 = v.proteinG.fmt(),
                        carbs100 = v.carbsG.fmt(),
                        fat100 = v.fatG.fmt(),
                        grams = f.lastGrams?.fmt() ?: it.grams, // G23: the amount he logged last time
                        libraryId = f.id,
                        fromOff = false,
                    )
                }
                return
            }
            val hebrew = profiles.get()?.language == Language.HE
            _state.update { s ->
                when (val r = off.lookup(code, hebrew)) {
                    is LookupResult.Found -> s.copy(
                        phase = BarcodePhase.FOUND,
                        barcode = code,
                        name = r.product.name,
                        kcal100 = r.product.kcalPer100g.fmt(),
                        protein100 = r.product.proteinPer100g.fmt(),
                        carbs100 = r.product.carbsPer100g.fmt(),
                        fat100 = r.product.fatPer100g.fmt(),
                        servingGrams = r.product.servingGrams,
                        grams = (r.product.servingGrams ?: DEFAULT_GRAMS).fmt(),
                        libraryId = null,
                        fromOff = true,
                    )
                    LookupResult.NotFound -> s.copy(phase = BarcodePhase.NOT_FOUND, barcode = code)
                    LookupResult.Offline -> s.copy(phase = BarcodePhase.OFFLINE, barcode = code)
                }
            }
        }

        /** F1-64 (D191-08): the photo way's camera didn't open or took no photo — the screen says so (no crash). */
        fun cameraUnavailable() = _state.update { it.copy(phase = BarcodePhase.CAMERA_OFF) }

        fun retry() = viewModelScope.launch { _state.value.barcode?.let { lookup(it) } }

        fun edit(block: BarcodeUiState.() -> BarcodeUiState) =
            _state.update { it.block().copy(invalid = false, overCap = false) }

        /** Saves the product (per 100 g, with barcode) to the library and logs the eaten amount. */
        fun log() = viewModelScope.launch {
            val s = _state.value
            if (s.saving) return@launch
            val code = s.barcode ?: return@launch
            val v = validated(s) ?: return@launch
            _state.update { it.copy(saving = true) }
            // SM-F-09: Back can't stop it halfway; a retry after a process kill reuses the id (logged once).
            val logged = try {
                write(s, code, v)
            } catch (e: app.kalil.data.journal.DayClosedException) {
                // 011 review R7 (D-94): not stuck in "saving"; „פתח והוסף“ runs this log again (the product saved
                // already is his own row now, so never a second one).
                _state.update { it.copy(saving = false) }
                library.dayLockAsks.instead(e) { logged(write(_state.value, code, v)) }
                return@launch
            } finally {
                if (!_state.value.done) _state.update { it.copy(saving = false) }
            }
            logged(logged)
        }

        private fun logged(outcome: app.kalil.data.repo.LogOutcome?) {
            outcome?.let(undo::emit)
            _state.update { it.copy(done = true, saving = false) }
        }

        private suspend fun write(s: BarcodeUiState, code: String, v: Pair<LibraryComponent, Double>) =
            withContext(NonCancellable) {
                // A-19: his own product logs as that row (its values untouched); a new one is saved first (FR-007).
                val food = s.libraryId?.let { library.get(it) }
                    ?: library.saveProduct(code, s.name.trim(), v.first).also { saved ->
                        _state.update { it.copy(libraryId = saved.id) }
                    }
                // T407: the package's serving chip logs as "1 serving · N g" (grams stay the kcal source).
                val counted = s.servingGrams?.takeIf { it == v.second }
                    ?.let { 1.0 to app.kalil.food.MyFoods.UNIT_SERVING }
                // R2: his archived product, scanned and logged, is restored in the log's transaction (1.5.0)
                library.logAmount(
                    food.id,
                    v.second,
                    s.slot,
                    entryId = entryId,
                    day = s.day,
                    counted = counted,
                    unarchive = true,
                )
            }

        /** Same sanity bounds as everywhere (NutritionValidator); null = invalid input (review P4 #6). */
        private fun validated(s: BarcodeUiState): Pair<LibraryComponent, Double>? {
            val kcal = s.kcal100.num()
            val macros = listOf(s.protein100, s.carbs100, s.fat100).map { it.num() ?: 0.0 }
            val grams = s.grams.num()
            val ok = s.name.isNotBlank() &&
                kcal != null &&
                kcal in 0.0..MAX_KCAL_PER_100 &&
                macros.all { it in 0.0..LibraryRepository.PER_100 } &&
                grams != null &&
                grams > 0 &&
                grams <= NutritionValidator.MAX_GRAMS_PER_ITEM
            // F1-24 (FR-L53): the eaten amount stays within the per-item caps (kcal, each macro).
            val share = (grams ?: 0.0) / LibraryRepository.PER_100
            val overCap = ok &&
                NutritionValidator.overItemCap(kcal * share, macros[0] * share, macros[1] * share, macros[2] * share)
            if (!ok || overCap) {
                _state.update { it.copy(invalid = true, overCap = overCap) }
                return null
            }
            return LibraryComponent(
                s.name.trim(),
                LibraryRepository.PER_100,
                kcal,
                macros[0],
                macros[1],
                macros[2],
            ) to
                grams
        }

        private fun String.num() = typedDecimal(this).toDoubleOrNull()?.takeIf { it.isFinite() }

        private fun Double.fmt(): String = if (this % 1.0 ==
            0.0
        ) {
            toLong().toString()
        } else {
            "%.1f".format(java.util.Locale.ROOT, this)
        }

        companion object {
            private const val ENTRY_ID = "new_entry_id"
            private const val DEFAULT_GRAMS = 100.0

            /** Pure fat is ~900 kcal per 100 g; anything above is a typo. */
            private const val MAX_KCAL_PER_100 = 900.0
        }
    }
