package app.kalil.ui.claudemeal

import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.claude.ClaudeMealInbox
import app.kalil.data.settings.SettingsStore
import app.kalil.food.snapPhoto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App-wide pieces of the Claude food flow (D-52): the one-time guide, "Paste from Claude", the Claude tab. */
@HiltViewModel
class ClaudeFoodViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val inbox: ClaudeMealInbox,
        private val clock: app.kalil.data.repo.DayClock,
        secrets: app.kalil.data.secrets.SecretStore,
        private val local: app.kalil.data.local.DeviceLocalStore,
        /** 005 T471: the handoff photos (cache/capture, swept after 24 h). */
        val photos: app.kalil.food.HandoffPhotos,
        private val loop: app.kalil.claude.SnapLoop,
        /** 007 T526: whether „הדבק“ is highlighted (null in a view model built by hand = never). */
        private val paste: app.kalil.claude.PasteHighlight? = null,
        /** 008 FR-E20: „שמור לאחר כך“ on the preview — the one snap writer (null in a view model built by hand). */
        private val food: app.kalil.data.repo.FoodRepository? = null,
        private val photoStore: app.kalil.food.PhotoStore? = null,
        private val undo: app.kalil.food.UndoEvents? = null,
    ) : ViewModel() {
        private val pasteOn = kotlinx.coroutines.flow.MutableStateFlow(false)

        /** 007 FR-M17 (A-22): „הדבק“ highlighted — recomputed each time the "+" sheet or Add food is shown. */
        val pasteHighlighted: StateFlow<Boolean> = pasteOn

        fun refreshPasteHint() = viewModelScope.launch { pasteOn.value = paste?.highlighted() == true }

        /** 005 T472 (D-64): the experiment "send the photo straight to Claude" — null until loaded, default off. */
        val handoffEnabled: StateFlow<Boolean?> = readOnEach<Boolean?>(local.changes, false) { local.handoffEnabled() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        fun setHandoffEnabled(on: Boolean) = viewModelScope.launch { loop.setEnabled(on) }

        /** A-15: his "זה עבד?" answer (null = not answered); "No" lists "Copy instructions" first in the sheet. */
        val handoffWorked: StateFlow<Boolean?> = readOnEach(local.changes, null) { local.handoffWorked() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        val askWorked: StateFlow<Boolean> = loop.askWorked

        fun handoffSent() = viewModelScope.launch { loop.handoffSent() }

        /**
         * 008 FR-E20 (D-71): „שמור לאחר כך“ — the previewed photo is kept as a pending entry for the meal of the clock
         * (the same writer as the Today chip and the shortcut); Undo on Today. Nothing goes to Claude.
         * F1-02: [onSaved] (close the preview) runs once the entry is written — on a closed day only after „פתח והוסף“;
         * „ביטול“ leaves the photo in the preview.
         */
        fun saveForLater(file: java.io.File, onSaved: () -> Unit = {}) = viewModelScope.launch {
            val repo = food ?: return@launch
            val store = photoStore ?: return@launch
            if (!savingLater.add(file.path)) return@launch // a second tap while this one saves
            try {
                val slot = repo.preselect(null, null)
                val id = app.kalil.data.repo.DayClock.newId()
                repo.snapPhoto(store, file, { app.kalil.data.repo.SnapRequest(id, it, slot) }) { out ->
                    undo?.emit(out.undo.with(snapSlot = slot))
                    onSaved()
                }
            } finally {
                savingLater.remove(file.path)
            }
        }

        private val savingLater = java.util.Collections.synchronizedSet(mutableSetOf<String>())

        suspend fun askAtSnap(): Boolean = loop.askAtSnap()

        fun answerWorked(worked: Boolean) = viewModelScope.launch { loop.answer(worked) }

        fun askLater() = viewModelScope.launch { loop.later() }

        /** R1-07 (A-14): every Snap also sweeps `cache/capture/` (> 24 h), not only the process start. */
        fun sweepPhotos() = viewModelScope.launch(Dispatchers.IO) { runCatching { photos.sweep() } }

        /** 005 T473 (A-10): a Kalil-side Snap event (Snap, source pick, Copy instructions). */
        fun record(type: app.kalil.core.claude.LoopEventType) = viewModelScope.launch { loop.record(type) }

        /** null until loaded — the first tap must not skip the guide by racing the read. */
        val guideSeen: StateFlow<Boolean?> = settings.claudeGuideSeen
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        /**
         * FR-E10 / DR-25 (P6): the Claude tab shows only when Claude really works — a repo, a key GitHub accepts, and
         * at least one review synced. Half set up = the setup card in Settings, never an empty tab.
         */
        val claudeConnected: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(
            settings.settings,
            secrets.observeIsSet(app.kalil.data.secrets.SecretKey.GITHUB_TOKEN),
            ::claudeTabVisible,
        ).stateIn(viewModelScope, SharingStarted.Eagerly, false)

        fun guideDone() = viewModelScope.launch { settings.setClaudeGuideSeen() }

        /** T460c: the instructions are in a Claude Project — Snap then only opens Claude (null until loaded). */
        val projectSetUp: StateFlow<Boolean?> = settings.claudeProjectSetUp
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        fun setProjectSetUp(on: Boolean) = viewModelScope.launch { settings.setClaudeProjectSetUp(on) }

        /** C-06: the meal he chose before leaving for Claude (null = by time). */
        fun mealHint(slot: String?, day: String? = null) {
            inbox.mealHint(slot, clock.nowMillis())
            inbox.dayHint(day, clock.nowMillis()) // T408: an earlier day from Today's ‹ day ›, else now
        }

        /** "הדבק מ-Claude": whatever is on the clipboard goes to the review screen, which says if it isn't a meal. */
        fun paste() {
            val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
            inbox.put(runCatching { clip?.getItemAt(0)?.coerceToText(context)?.toString() }.getOrNull().orEmpty())
        }
    }

/**
 * R2-08: [read] on every [changes] emission, on IO (a file read, never on Main); a broken store gives [fallback]
 * (OFF = the 1.4.1 route; unanswered), never a crash. R3-05: caught per emission — the flow keeps following the
 * store, so the switch shows the next good read instead of staying on the fallback for good.
 */
internal fun <T> readOnEach(changes: Flow<Int>, fallback: T, read: suspend () -> T): Flow<T> =
    changes.map {
        try {
            read()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            fallback
        }
    }.flowOn(Dispatchers.IO)

/** DR-25: a repo, a stored key GitHub hasn't rejected, and at least one synced review. */
internal fun claudeTabVisible(s: app.kalil.data.settings.AppSettings, tokenSet: Boolean): Boolean =
    s.dataRepo != null &&
        tokenSet &&
        s.lastClaudeRunAt != null &&
        s.syncError != app.kalil.sync.SyncService.ERROR_UNAUTHORIZED
