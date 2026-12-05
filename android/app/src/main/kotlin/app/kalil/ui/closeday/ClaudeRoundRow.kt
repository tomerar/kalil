package app.kalil.ui.closeday

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.claude.ClaudeHandoff
import app.kalil.claude.ClaudeInstructions
import app.kalil.claude.SnapLoop
import app.kalil.core.claude.ClaudeRound
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.day.PendingItem
import app.kalil.food.PhotoStore
import app.kalil.ui.today.slotName
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject

/** One photo of a round as sent: its entry, its file (relative, in the photo store), its ref and its line. */
@Serializable
data class RoundPhoto(val entryId: String, val photoPath: String, val ref: String, val line: String)

/**
 * A round on its way: the text on the clipboard, the photos, and how many have been sent ([sent] = all → done).
 * T555 R6: [day] is the logical day it was started for — another day's sheet never continues it.
 */
@Serializable
data class RoundPlan(val text: String, val photos: List<RoundPhoto>, val sent: Int = 0, val day: String = "") {
    val done: Boolean get() = sent >= photos.size

    /** Still the round to continue on [day]'s sheet: same day, and an unsent photo still waits ([pending] ids). */
    fun continues(day: String, pending: Set<String>): Boolean =
        !done && this.day == day && photos.drop(sent).any { it.entryId in pending }
}

/** How the round reaches Claude; tests play the phone. */
val LocalRoundSend = staticCompositionLocalOf<(Context, Intent) -> ClaudeHandoff.Outcome> {
    { context, intent -> ClaudeHandoff.send(ClaudeHandoff.AndroidLauncher(context), intent, storeIfMissing = false) }
}

/**
 * 008 FR-E27 (D-77, A-14) „שלח הכל ל-Claude“: refs first (one write), the round text on the clipboard (the D-60
 * route), then the photos — one at a time („שלח תמונה 2 מתוך 3“) or, with „שליחה מרובה“ on, all in one share. The
 * plan is kept in the saved state: a trip to Claude (or a process death) comes back to the next photo.
 */
@HiltViewModel
class ClaudeRoundViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val food: FoodRepository,
        settings: SettingsStore,
        private val loop: SnapLoop,
    ) : ViewModel() {
        private val _plan = MutableStateFlow(
            handle.get<String>(KEY)?.let { runCatching { json.decodeFromString<RoundPlan>(it) }.getOrNull() },
        )
        val plan: StateFlow<RoundPlan?> = _plan.asStateFlow()

        val multiShare: StateFlow<Boolean> = settings.roundMultiShare.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            false,
        )
        val projectSetUp: StateFlow<Boolean> =
            settings.claudeProjectSetUp.stateIn(viewModelScope, SharingStarted.Eagerly, false)

        /**
         * The round for [photos] (meal name and „13:10“ each, in the app language): refs written, the text built with
         * [instructions] first when the Project isn't set up. Null = no photo is pending any more.
         */
        suspend fun start(
            day: String,
            photos: List<Pair<PendingItem, Pair<String, String>>>,
            instructions: String?,
            ask: String,
        ): RoundPlan? {
            val refs = food.roundRefs(photos.map { it.first.entryId }) { ClaudeRound.ref() }
            val kept = photos.filter { it.first.entryId in refs && it.first.photoPath != null }.ifEmpty { return null }
            val round = kept.map { (p, named) ->
                ClaudeRound.Photo(named.first, named.second, refs.getValue(p.entryId))
            }
            val plan = RoundPlan(
                ClaudeRound.text(instructions, round, ask),
                kept.mapIndexed { i, (p, _) ->
                    RoundPhoto(p.entryId, p.photoPath!!, round[i].ref, ClaudeRound.line(i + 1, round[i]))
                },
                day = day,
            )
            save(plan)
            loop.roundSent(plan.photos.size)
            return plan
        }

        fun sent(count: Int) {
            _plan.value?.let { save(it.copy(sent = it.sent + count)) }
        }

        fun reset() {
            handle.remove<String>(KEY)
            _plan.value = null
        }

        private fun save(plan: RoundPlan) {
            handle[KEY] = json.encodeToString(plan)
            _plan.value = plan
        }

        private companion object {
            const val KEY = "claude_round"
            val json = Json { ignoreUnknownKeys = true }
        }
    }

/**
 * The row above the pending photos of [day]: „שלח הכל ל-Claude (N)“, then „שלח תמונה 2 מתוך 3“ until every photo
 * went. T555 R6: a plan for another day, or one whose unsent photos were all finished meanwhile, is not continued.
 */
@Composable
fun ClaudeRoundRow(
    day: String,
    pending: List<PendingItem>,
    viewModel: ClaudeRoundViewModel = hiltViewModel(key = "claude-round"),
) {
    val context = LocalContext.current
    val send = LocalRoundSend.current
    val scope = rememberCoroutineScope()
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    val multi by viewModel.multiShare.collectAsStateWithLifecycle()
    val setUp by viewModel.projectSetUp.collectAsStateWithLifecycle()
    val sendable = pending.filter { !it.missing && it.photoPath != null }
    val named = sendable.map { p ->
        p to (stringResource(slotName(p.slot)) to "%02d:%02d".format(p.minute / HOUR % DAY_HOURS, p.minute % HOUR))
    }
    val ask = stringResource(R.string.close_day_round_ask)
    val waiting = pending.map { it.entryId }.toSet()
    val current = plan?.takeIf { it.continues(day, waiting) }
    if (sendable.isEmpty() && current == null) return
    Column(Modifier.padding(horizontal = 16.dp)) {
        FilledTonalButton(
            onClick = {
                scope.launch {
                    val p = current ?: viewModel.start(
                        day,
                        named,
                        ClaudeInstructions.text(context).takeUnless { setUp },
                        ask,
                    ) ?: return@launch
                    if (current == null) copy(context, p.text)
                    viewModel.sent(sendNext(context, p, multi, send, waiting))
                }
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                if (current == null || current.sent == 0) {
                    stringResource(R.string.close_day_round_send, current?.photos?.size ?: sendable.size)
                } else {
                    stringResource(R.string.close_day_round_next, current.sent + 1, current.photos.size)
                },
            )
        }
        if (pending.any { it.missing }) {
            Text(
                stringResource(R.string.close_day_round_missing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Sends what's next of [plan]; returns how many photos went (0 = nothing could open, the text stays copied). */
private fun sendNext(
    context: Context,
    plan: RoundPlan,
    multi: Boolean,
    send: (Context, Intent) -> ClaudeHandoff.Outcome,
    waiting: Set<String>,
): Int {
    // T555 R6: photos finished meanwhile (a size chip, a review) are passed over, never sent.
    val unsent = plan.photos.drop(plan.sent)
    val skipped = unsent.takeWhile { it.entryId !in waiting }.size
    val left = unsent.drop(skipped).filter { it.entryId in waiting }
    if (left.isEmpty()) return skipped
    val shared = left.map { shareable(context, it.photoPath) }
    if (shared.any { it == null }) return 0
    val uris = shared.filterNotNull()
    val (intent, count) = if (multi && plan.sent == 0) {
        ClaudeHandoff.buildMultiple(uris, plan.text) to unsent.size - skipped
    } else {
        ClaudeHandoff.build(uris.first(), left.first().line) to 1
    }
    return if (send(context, intent) == ClaudeHandoff.Outcome.NONE) 0 else skipped + count
}

/** A copy in the shared capture folder (the only path the FileProvider exposes; swept after 24 h). */
private fun shareable(context: Context, path: String): android.net.Uri? = runCatching {
    val photo = PhotoStore.resolve(context.filesDir, path)?.takeIf { it.isFile } ?: return null
    val dir = PhotoStore.captureDir(context).apply { mkdirs() }
    val copy = File(dir, "round-${photo.name}").also { photo.copyTo(it, overwrite = true) }
    ClaudeHandoff.uriFor(context, copy)
}.getOrNull()

private fun copy(context: Context, text: String) {
    runCatching {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("Kalil round", text))
    }
}

private const val HOUR = 60
private const val DAY_HOURS = 24
