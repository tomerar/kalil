package app.kalil.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.kalil.claude.AcceptResult
import app.kalil.claude.ClaudeActions
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            runCatching { block() }.onFailure { Log.w("KalilNotify", "receiver failed", it) }
        } finally {
            pending.finish()
        }
    }
}

/** Exact alarm for the next due message, plus boot / app update (alarms don't survive those). */
@AndroidEntryPoint
class ClaudeAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var notifier: ClaudeNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val ok =
            intent.action in
                setOf(ClaudeNotifier.ACTION_DELIVER, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)
        if (ok) runAsync { notifier.deliver() }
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
                    if (r != AcceptResult.APPLIED && r != AcceptResult.CLOSED) notifier.postReviewNeeded(id)
                }
                ClaudeNotifier.ACTION_DISMISS -> {
                    actions.dismiss(id)
                    notifier.cancel(id)
                }
            }
        }
    }
}
