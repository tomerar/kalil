package app.kalil.ui.safety

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.target.ProfileSnapshot
import app.kalil.core.target.SafetyAnswer
import app.kalil.core.target.SafetyCheck
import app.kalil.core.target.SafetyOffer
import app.kalil.data.local.DeviceLocalStore
import app.kalil.target.SafetyApplier
import app.kalil.target.SafetyUndo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The check's three screens: the question, the explanations with their offers, and „נשמר“ with „בטל“. */
enum class SafetyStage { QUESTION, RESULT, APPLIED }

/**
 * 013 FR-C03 (SC-C4, A-12): everything the check knows, in memory only. [toString] shows nothing, so a log line or a
 * crash report built from state can never carry an answer. [before]/[after] are the target settings around the
 * accepted offers (before → after, A-2).
 */
data class SafetyUiState(
    val stage: SafetyStage = SafetyStage.QUESTION,
    val answers: Set<SafetyAnswer> = emptySet(),
    val offers: List<SafetyOffer> = emptyList(),
    val accepted: Set<SafetyOffer.Change> = emptySet(),
    val before: ProfileSnapshot? = null,
    val busy: Boolean = false,
    /** R-14: the last apply or undo could not be written (a database error) — a calm line, nothing half-written. */
    val failed: Boolean = false,
    /** He has left the check: the screen draws nothing while the next one comes in (no flash of the question). */
    val finished: Boolean = false,
) {
    /** The profile after the accepted offers (pure `:core`, nothing written yet). */
    val after: ProfileSnapshot? get() = before?.let { SafetyCheck.apply(it, accepted) }

    override fun toString(): String = "SafetyUiState"
}

/**
 * 013 FR-C03 (A-2, A-5, A-11, A-12): one check — onboarding, Settings › „היעד שלי“ and the home card share it. No
 * `SavedStateHandle` and nothing saveable: a process death forgets the answers and the check starts over. Finishing
 * writes only `safetyCheckDone` (DeviceLocalStore). Offers are applied by [SafetyApplier]; „בטל“ restores them.
 */
@HiltViewModel
class SafetyCheckViewModel
    @Inject
    constructor(
        private val applier: SafetyApplier,
        private val local: DeviceLocalStore,
    ) : ViewModel() {
        private val _state = MutableStateFlow(SafetyUiState())
        val state: StateFlow<SafetyUiState> = _state.asStateFlow()

        private val _done = Channel<Unit>(Channel.BUFFERED)

        /** One event when he leaves the check (any answer, any path). */
        val done: Flow<Unit> = _done.receiveAsFlow()

        private var undoToken: SafetyUndo? = null

        /** Multiple select; „אף אחד מאלה“ is the empty set (the default). */
        fun toggle(answer: SafetyAnswer) = _state.update {
            if (it.stage != SafetyStage.QUESTION) it else it.copy(answers = it.answers.symmetricDifference(answer))
        }

        fun none() = _state.update { if (it.stage != SafetyStage.QUESTION) it else it.copy(answers = emptySet()) }

        /** „המשך“ on the question: the explanations and offers, or straight on when there is nothing to say. */
        fun next() = viewModelScope.launch {
            val s = _state.value
            if (s.stage != SafetyStage.QUESTION || s.busy) return@launch
            _state.update { it.copy(busy = true) }
            val basis = withContext(Dispatchers.IO) { applier.basis() }
            val offers = basis?.let { SafetyCheck.offers(s.answers, it.profile, it.currentWeightKg, it.trendKg) }
                .orEmpty()
            if (s.answers.isEmpty() && offers.isEmpty()) {
                finish()
                return@launch
            }
            _state.update {
                it.copy(
                    stage = SafetyStage.RESULT,
                    offers = offers,
                    accepted = emptySet(),
                    before = basis?.profile,
                    busy = false,
                )
            }
        }

        fun accept(offer: SafetyOffer.Change, on: Boolean) = _state.update {
            if (it.stage !=
                SafetyStage.RESULT
            ) {
                it
            } else {
                it.copy(accepted = if (on) it.accepted + offer else it.accepted - offer)
            }
        }

        /** „המשך“ on the explanations: applies what he accepted in one go (F75 M1), or just goes on. */
        fun apply() = viewModelScope.launch {
            val s = _state.value
            if (s.stage != SafetyStage.RESULT || s.busy) return@launch
            if (s.accepted.isEmpty()) {
                finish()
                return@launch
            }
            _state.update { it.copy(busy = true, failed = false) }
            val applied = written { applier.apply(s.accepted) } ?: return@launch
            undoToken = applied.getOrNull()
            if (undoToken == null) {
                finish() // nothing left to tighten (e.g. changed meanwhile)
                return@launch
            }
            _state.update { it.copy(stage = SafetyStage.APPLIED, busy = false) }
        }

        /** „בטל“: the profile and its target row as they were; back to the offers (one apply, one undo). */
        fun undo() = viewModelScope.launch {
            val token = undoToken ?: return@launch
            if (_state.value.stage != SafetyStage.APPLIED || _state.value.busy) return@launch
            _state.update { it.copy(busy = true, failed = false) }
            written { applier.undo(token) } ?: return@launch
            undoToken = null
            _state.update { it.copy(stage = SafetyStage.RESULT, accepted = emptySet(), busy = false) }
        }

        /**
         * R-14: one write (apply or undo) in its own transaction. A database error never crashes the check: the state
         * gets [SafetyUiState.failed] and its buttons back, and null tells the caller to stop. Nothing is logged here
         * (SC-C4: the check's files never log).
         */
        private suspend fun <T> written(write: suspend () -> T): Result<T>? = try {
            Result.success(withContext(Dispatchers.IO) { write() })
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception,
        ) {
            _state.update { it.copy(busy = false, failed = true) }
            null
        }

        /** „לא עכשיו“: nothing changes. */
        fun decline() = viewModelScope.launch { finish() }

        /** System Back: the explanations go back to the question; „נשמר“ goes on. False = leave the check. */
        fun back(): Boolean = when (_state.value.stage) {
            SafetyStage.QUESTION -> false
            SafetyStage.RESULT -> {
                _state.update { it.copy(stage = SafetyStage.QUESTION, offers = emptyList(), accepted = emptySet()) }
                true
            }
            SafetyStage.APPLIED -> {
                viewModelScope.launch { finish() }
                true
            }
        }

        fun continueAfterApply() = viewModelScope.launch { if (_state.value.stage == SafetyStage.APPLIED) finish() }

        private suspend fun finish() {
            withContext(Dispatchers.IO) { local.markSafetyCheckDone() }
            forget()
            _done.send(Unit)
        }

        /** The answers leave memory as soon as he is done. */
        private fun forget() {
            undoToken = null
            _state.value = SafetyUiState(finished = true)
        }

        /** Coming back to the check (Back from the next onboarding step): a fresh question, nothing remembered. */
        fun restartIfFinished() = _state.update { if (it.finished) SafetyUiState() else it }

        override fun onCleared() = forget()

        private fun <T> Set<T>.symmetricDifference(x: T): Set<T> = if (x in this) this - x else this + x
    }

/**
 * 013 FR-C03 (A-5, A-32): whether home shows the one-time „בדיקה קצרה לפני שממשיכים (30 שניות)“ card — a profile
 * exists and the check was never finished or put away on this phone. Only the flag is read and written.
 */
@HiltViewModel
class SafetyCardViewModel
    @Inject
    constructor(
        private val profiles: app.kalil.data.repo.ProfileRepository,
        private val local: DeviceLocalStore,
    ) : ViewModel() {
        private val shown = MutableStateFlow(false)
        val show: StateFlow<Boolean> = shown.asStateFlow()

        /** On every return to home (the check may have just been finished). */
        fun refresh() {
            viewModelScope.launch {
                shown.value = runCatching {
                    withContext(Dispatchers.IO) { profiles.get() != null && !local.safetyCheckDone() }
                }.getOrDefault(false)
            }
        }

        /** ✕: never again on this phone. */
        fun dismiss() {
            shown.value = false
            viewModelScope.launch { withContext(Dispatchers.IO) { local.markSafetyCheckDone() } }
        }
    }
