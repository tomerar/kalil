package app.kalil.ui.coach

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.ChatTurn
import app.kalil.ai.FatalReason
import app.kalil.coach.CoachContextLoader
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.coach.CoachContextBuilder
import app.kalil.core.model.CoachNoteSource
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CoachError { NO_KEY, AI_OFF, UNAVAILABLE, LIMIT, NO_PROFILE }

@Immutable
data class CoachUiState(
    /** Claude's latest `memory/coach-notes.md` (US7 #4). */
    val notes: String? = null,
    val turns: List<ChatTurn> = emptyList(),
    val sending: Boolean = false,
    val error: CoachError? = null,
)

/**
 * Coach chat (T089, US7 #2, FR-062): every question goes with a fresh deterministic context; the
 * answer is text only — nothing here can change a target, a log or a setting. The chat lives for
 * this screen only (not stored).
 */
@HiltViewModel
class CoachViewModel
    @Inject
    constructor(
        private val ai: AiProvider,
        private val loader: CoachContextLoader,
        private val limiter: AiRateLimiter,
        private val db: KalilDatabase,
        private val clock: DayClock,
    ) : ViewModel() {
        private val _state = MutableStateFlow(CoachUiState())
        val state: StateFlow<CoachUiState> = _state

        init {
            viewModelScope.launch {
                val notes = db.coachNoteDao().all()
                    .filter { it.deletedAt == null && it.source == CoachNoteSource.CLAUDE_REPO }
                    .maxByOrNull { it.fetchedAt }?.content
                _state.update { it.copy(notes = notes) }
            }
        }

        fun send(text: String, language: String) {
            val question = text.trim().take(MAX_QUESTION)
            if (question.isEmpty() || _state.value.sending) return
            val turns = _state.value.turns + ChatTurn(fromOwner = true, text = question)
            _state.update { it.copy(turns = turns, sending = true, error = null) }
            viewModelScope.launch {
                // Never leave the screen stuck in "sending" (e.g. a database error).
                val error = runCatching { answer(turns, language) }.getOrElse { CoachError.UNAVAILABLE }
                _state.update { it.copy(sending = false, error = error) }
            }
        }

        private suspend fun answer(turns: List<ChatTurn>, language: String): CoachError? {
            val stamp = clock.stamp()
            if (limiter.tryAcquire(stamp.epochMillis, stamp.logicalDay) !is AiRateLimiter.Decision.Allowed) {
                return CoachError.LIMIT
            }
            val input = loader.load(language) ?: return CoachError.NO_PROFILE
            return when (
                val r = ai.chat(CoachContextBuilder.systemPrompt(language), CoachContextBuilder.build(input), turns)
            ) {
                is AiResult.Ok -> {
                    _state.update { it.copy(turns = it.turns + ChatTurn(fromOwner = false, text = r.value)) }
                    null
                }
                is AiResult.Retryable -> CoachError.UNAVAILABLE
                is AiResult.Fatal -> when (r.reason) {
                    FatalReason.NO_KEY, FatalReason.BAD_KEY -> CoachError.NO_KEY
                    FatalReason.AI_OFF -> CoachError.AI_OFF
                    FatalReason.BAD_REQUEST, FatalReason.NOT_IN_FREE_TIER, FatalReason.MODEL_NOT_FOUND ->
                        CoachError.UNAVAILABLE
                }
            }
        }

        private companion object {
            const val MAX_QUESTION = 1000
        }
    }
