package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.model.Language
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.ProfileDao
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.food.barcode.BarcodeScanner
import app.kalil.food.barcode.LookupResult
import app.kalil.food.barcode.OpenFoodFacts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

enum class BarcodePhase { READY, SCANNING, FOUND, NOT_FOUND, NO_BARCODE, OFFLINE }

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
        private val slot = handle.get<String>("slot")?.let { s -> MealSlot.entries.firstOrNull { it.name == s } }
        private val _state = MutableStateFlow(BarcodeUiState())
        val state: StateFlow<BarcodeUiState> = _state.asStateFlow()

        fun target() = photos.newCaptureTarget()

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
                _state.update {
                    it.copy(
                        phase = BarcodePhase.FOUND,
                        barcode = code,
                        name = f.name,
                        kcal100 = f.kcalPerServing.fmt(),
                        protein100 = f.proteinG.fmt(),
                        carbs100 = f.carbsG.fmt(),
                        fat100 = f.fatG.fmt(),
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
                    )
                    LookupResult.NotFound -> s.copy(phase = BarcodePhase.NOT_FOUND, barcode = code)
                    LookupResult.Offline -> s.copy(phase = BarcodePhase.OFFLINE, barcode = code)
                }
            }
        }

        fun retry() = viewModelScope.launch { _state.value.barcode?.let { lookup(it) } }

        fun edit(block: BarcodeUiState.() -> BarcodeUiState) = _state.update(block)

        /** Saves the product (per 100 g, with barcode) to the library and logs the eaten amount. */
        fun log() = viewModelScope.launch {
            val s = _state.value
            val code = s.barcode ?: return@launch
            val kcal = s.kcal100.num() ?: return@launch
            val grams = s.grams.num()?.takeIf { it > 0 } ?: return@launch
            if (s.name.isBlank()) return@launch
            val per100 =
                LibraryComponent(
                    s.name.trim(),
                    LibraryRepository.PER_100,
                    kcal,
                    s.protein100.num() ?: 0.0,
                    s.carbs100.num() ?: 0.0,
                    s.fat100.num() ?: 0.0,
                )
            val food = library.saveProduct(code, s.name.trim(), per100)
            library.logAmount(food.id, grams, slot)?.let { undo.emit(UndoEvent.Logged(it)) }
            _state.update { it.copy(done = true) }
        }

        private fun String.num() = replace(',', '.').trim().toDoubleOrNull()

        private fun Double.fmt(): String = if (this % 1.0 ==
            0.0
        ) {
            toLong().toString()
        } else {
            "%.1f".format(java.util.Locale.ROOT, this)
        }

        companion object {
            private const val DEFAULT_GRAMS = 100.0
        }
    }
