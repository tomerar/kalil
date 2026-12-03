package app.kalil.ui.med

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.data.entity.MedSettingsEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.MedUndo
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The medication place's state (009). [loaded] false until Room answered — nothing is drawn before. */
data class MedPlaceState(
    val loaded: Boolean = false,
    val on: Boolean = false,
    val introSeen: Boolean = false,
    val skipped: Boolean = false,
    val medications: List<MedicationEntity> = emptyList(),
)

/** 009 T562: the module's place in Settings — the intro, the medications and the ⋮ actions. */
@HiltViewModel
class MedicationViewModel
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val module: ModuleState,
    ) : ViewModel() {
        private val skipped = kotlinx.coroutines.flow.MutableStateFlow(false)

        val state: StateFlow<MedPlaceState> =
            combine(repo.observeSettings(), repo.observeMedications(), skipped) { s, meds, skip ->
                place(s, meds, skip)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MedPlaceState())

        private fun place(s: MedSettingsEntity?, meds: List<MedicationEntity>, skip: Boolean) = MedPlaceState(
            loaded = true,
            on = s?.enabled == true,
            introSeen = s?.introSeenAt != null,
            skipped = skip,
            medications = meds,
        )

        /** FR-RX03: „הבנתי“ — shown once; again only from ⋮ › „על הליווי“. */
        fun introSeen() = viewModelScope.launch { repo.markIntroSeen() }

        fun skip() {
            skipped.value = true
        }

        /** ⋮ › „כבה“ (FR-RX04): the same write as the switch; [done] gets the Undo. */
        fun turnOff(done: (MedUndo) -> Unit) = viewModelScope.launch { done(module.setEnabled(false)) }

        fun undo(token: MedUndo) = viewModelScope.launch { module.undo(token) }

        /** ⋮ › „מחק את נתוני הליווי“ after both confirms (FR-RX06, A-8). */
        fun deleteAll(done: () -> Unit) = viewModelScope.launch {
            module.deleteAll()
            done()
        }

        private companion object {
            const val STOP_MS = 5_000L
        }
    }
