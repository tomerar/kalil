package app.kalil.claude

import app.kalil.data.local.DeviceLocalStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 005 the Snap loop on this phone (D-63, D-64): the "זה עבד?" question after the first handoff (A-15). Everything
 * lives in [DeviceLocalStore] (noBackupFilesDir) — never in PortableSettings, the settings DataStore or Auto
 * Backup (A-2).
 */
@Singleton
class SnapLoop
    @Inject
    constructor(private val local: DeviceLocalStore) {
        private val ask = MutableStateFlow(false)

        /** True = KalilApp asks "זה עבד?" now (at the first import after the first send). */
        val askWorked: StateFlow<Boolean> = ask.asStateFlow()

        /** A-15: the photo went to Claude (or the chooser); unanswered → asked at the next import or Snap. */
        suspend fun handoffSent() {
            if (local.handoffWorked() == null) local.setHandoffAskPending()
        }

        /** A fresh `kalil` block arrived (Share, banner or paste — every import route funnels through the review). */
        suspend fun answerImported() {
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
