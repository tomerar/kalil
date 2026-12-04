package app.kalil.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.kalil.claude.AcceptResult
import app.kalil.claude.ClaudeActions
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 011 A-5: every write from a notification button is journaled with its source (FR-H47). */
private val receiverScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default +
        app.kalil.data.journal.ChangeSource(app.kalil.core.journal.Source.NOTIFICATION),
)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            runCatching { block() }.onFailure { app.kalil.util.KLog.w("KalilNotify", "receiver failed", it) }
        } finally {
            pending.finish()
        }
    }
}

/** Accept / Dismiss straight from the notification. An invalid or stale proposal opens the feed instead. */
@AndroidEntryPoint
class ClaudeActionReceiver : BroadcastReceiver() {
    @Inject lateinit var actions: ClaudeActions

    @Inject lateinit var notifier: ClaudeNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ClaudeNotifier.EXTRA_MESSAGE_ID) ?: return
        runAsync {
            when (intent.action) {
                ClaudeNotifier.ACTION_ACCEPT -> {
                    notifier.cancel(id)
                    // Android blocks opening an activity from here: ask for a tap instead.
                    val r = actions.accept(id)
                    if (r == AcceptResult.STALE || r == AcceptResult.INVALID) notifier.postReviewNeeded(id)
                }
                ClaudeNotifier.ACTION_DISMISS -> {
                    actions.dismiss(id)
                    notifier.cancel(id)
                }
            }
        }
    }
}
