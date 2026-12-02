package app.kalil.claude

import app.kalil.core.claude.LoopEvent
import app.kalil.core.claude.LoopEventType
import app.kalil.core.claude.SnapLoopStats
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 005 the Snap loop on this phone (D-63, D-64): the loop events (T473, A-10) and the "זה עבד?" question after the
 * first handoff (A-15). Everything lives in [DeviceLocalStore] (noBackupFilesDir) — never in PortableSettings, the
 * settings DataStore, Auto Backup or the crash log (A-1, A-2). Nothing is uploaded.
 */
@Singleton
class SnapLoop(private val local: DeviceLocalStore, private val now: () -> Long) {
    @Inject
    constructor(local: DeviceLocalStore, clock: DayClock) : this(local, clock::nowMillis)

    private val ask = MutableStateFlow(false)

    /** True = KalilApp asks "זה עבד?" now (at the first import after the first send). */
    val askWorked: StateFlow<Boolean> = ask.asStateFlow()

    /**
     * A-10 rule 8: persisted at once (a process death between events is safe), the last 200 kept. R1-04: off the main
     * thread, and a write that fails (no space, a broken file) is lost quietly — a stat never crashes or blocks a Snap.
     */
    suspend fun record(type: LoopEventType) {
        val at = now() // R2-03: stamped at the call, not when its write gets the lock
        safe(Unit) { write(type, at) }
    }

    suspend fun events(): List<LoopEvent> = safe(emptyList()) { SnapLoopStats.decode(local.loopEvents()) }

    /** A-15: the photo went to Claude (or the chooser); unanswered → asked at the next import or Snap. */
    suspend fun handoffSent() {
        val at = now()
        safe(Unit) {
            write(LoopEventType.HANDOFF_SENT, at)
            if (local.handoffWorked() == null) local.setHandoffAskPending()
        }
    }

    /** 008 FR-E27 (A-12): a Claude round of [photos] left Kalil. */
    suspend fun roundSent(photos: Int) {
        val at = now()
        safe(Unit) {
            local.updateLoopEvents {
                val event = LoopEvent(LoopEventType.ROUND_SENT, at, photos)
                SnapLoopStats.encode(SnapLoopStats.append(SnapLoopStats.decode(it), event))
            }
        }
    }

    /** A fresh `kalil` block arrived (Share, banner or paste — every import route funnels through the review). */
    suspend fun answerImported() {
        val at = now()
        safe(Unit) {
            write(LoopEventType.ANSWER_IMPORTED, at)
            if (local.handoffAskAtImport()) ask.value = true
        }
    }

    /** A-15: no import came after the send (or he said "later" once) — the next Snap asks first. */
    suspend fun askAtSnap(): Boolean = safe(false) { local.handoffAskPending() }.also { if (it) ask.value = true }

    /** R1-05: the dialog closes first, then the answer is stored — a second tap can't answer twice. */
    suspend fun answer(worked: Boolean) {
        ask.value = false
        safe(Unit) { local.answerHandoffWorked(worked) }
    }

    /** R1-03: dismissed without an answer — asked at most once more, at the next Snap. */
    suspend fun later() {
        ask.value = false
        safe(Unit) { local.deferHandoffAsk() }
    }

    /** The Settings switch; R1-03: OFF also drops a pending question. */
    suspend fun setEnabled(on: Boolean) {
        if (!on) ask.value = false
        safe(Unit) { local.setHandoffEnabled(on) }
    }

    private suspend fun write(type: LoopEventType, at: Long) {
        val event = LoopEvent(type, at)
        local.updateLoopEvents { SnapLoopStats.encode(SnapLoopStats.append(SnapLoopStats.decode(it), event)) }
    }

    private suspend fun <T> safe(fallback: T, block: suspend () -> T): T = withContext(Dispatchers.IO) {
        runCatching { block() }.onFailure { if (it is CancellationException) throw it }.getOrDefault(fallback)
    }
}
