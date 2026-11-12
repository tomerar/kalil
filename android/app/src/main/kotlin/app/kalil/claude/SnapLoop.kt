package app.kalil.claude

import app.kalil.core.claude.LoopEvent
import app.kalil.core.claude.LoopEventType
import app.kalil.core.claude.SnapLoopStats
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    /** A-10 rule 8: persisted at once (a process death between events is safe), the last 200 kept. */
    suspend fun record(type: LoopEventType) {
        val event = LoopEvent(type, now())
        local.updateLoopEvents { SnapLoopStats.encode(SnapLoopStats.append(SnapLoopStats.decode(it), event)) }
    }

    suspend fun events(): List<LoopEvent> = SnapLoopStats.decode(local.loopEvents())

    /** A-15: the photo went to Claude (or the chooser); unanswered → asked at the next import or Snap. */
    suspend fun handoffSent() {
        record(LoopEventType.HANDOFF_SENT)
        if (local.handoffWorked() == null) local.setHandoffAskPending()
    }

    /** A fresh `kalil` block arrived (Share, banner or paste — every import route funnels through the review). */
    suspend fun answerImported() {
        record(LoopEventType.ANSWER_IMPORTED)
        if (local.handoffAskPending()) ask.value = true
    }

    /** A-15: no import came after the send — the next Snap asks first. */
    suspend fun askAtSnap(): Boolean = local.handoffAskPending().also { if (it) ask.value = true }

    suspend fun answer(worked: Boolean) {
        local.answerHandoffWorked(worked)
        ask.value = false
    }

    /** Dismissed without an answer: asked again at the next Snap. */
    fun later() {
        ask.value = false
    }
}
