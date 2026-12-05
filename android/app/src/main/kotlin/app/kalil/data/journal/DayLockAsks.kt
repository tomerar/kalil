package app.kalil.data.journal

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * D-94 (011 T612a): the open questions „<day> סגור. לפתוח אותו ולהוסיף?“. A food write that met a closed day (any entry
 * point: the app, Claude, a notification, the widget) leaves its [Ask] here instead of being lost; the app shows the
 * first one while it is open, and „פתח והוסף“ reopens [Ask.day] (its own change) and runs [Ask.then] — the same write
 * again. „ביטול“ drops that ask; what was being added stays where it came from (the Claude block, the photo, the
 * favorite, the notification).
 *
 * 011 review R13: a queue — a second write never replaces the first. An in-app ask ([Ask.inApp]: a screen to open,
 * whose lambda holds that activity's navigation) leaves with the screen that posted it ([dropInApp]), unless it is
 * keyed (F1-19: run by the screen showing when it is answered, or told as not added). A write's ask stays: its
 * [Ask.then] runs the write again (the writer's re-run, or a screen's [instead], which may also update that screen's
 * state — never navigate). A process death drops the queue: an in-app write is asked again when it is retried, and
 * a notification keeps its question (its action can be tapped again). F1-37: an ask stays until answered, however old;
 * the dialog names its day, and answering one whose day is already open writes once (an open day's reopen changes
 * nothing and journals nothing).
 */
@Singleton
class DayLockAsks
    @Inject
    constructor() {
        /**
         * A write waiting for [day] to open; [then] is the write itself (or, [inApp], the screen it was going to).
         * F1-19: an in-app ask with a [key] is run by whichever screen shows when it is answered — it stays through a
         * rotation.
         */
        class Ask(val day: String, val inApp: Boolean = false, val key: String? = null, val then: suspend () -> Unit)

        private val queue = ArrayDeque<Ask>()
        private val state = MutableStateFlow<Ask?>(null)

        /** The ask shown now (the oldest waiting one). */
        val ask: StateFlow<Ask?> = state.asStateFlow()

        fun post(ask: Ask) = edit { queue.addLast(ask) }

        /**
         * A screen that caught [e] asks with its own [then] (its tray, its review, its id) in place of the writer's
         * plain re-run of the change — one ask per write, never two.
         */
        fun instead(e: DayClosedException, then: suspend () -> Unit) = edit {
            val mine = Ask(e.day, then = then)
            val at = queue.indexOf(e.ask)
            if (at >= 0) queue[at] = mine else queue.addLast(mine)
        }

        /** The answered ask (null when none was open). */
        fun take(): Ask? = edit { queue.removeFirstOrNull() }

        /** „ביטול“: the shown ask goes; the next one (if any) shows. */
        fun cancel() {
            edit { queue.removeFirstOrNull() }
        }

        /** F1-08: a restore replaced the data these writes were for — every waiting question goes. */
        fun clear() {
            edit { queue.clear() }
        }

        /**
         * The screen that posted in-app asks went away (its activity was recreated): those can't navigate any more —
         * except a keyed one (F1-19), which the screen showing next runs.
         */
        fun dropInApp() {
            edit { queue.removeAll { it.inApp && it.key == null } }
        }

        private fun <T> edit(block: () -> T): T = synchronized(this) {
            block().also { state.value = queue.firstOrNull() }
        }
    }
