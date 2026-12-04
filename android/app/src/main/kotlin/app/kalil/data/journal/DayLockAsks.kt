package app.kalil.data.journal

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * D-94 (011 T612a): the one open question „היום סגור. לפתוח ולהוסיף?“. A food write that met a closed day (any entry
 * point: the app, Claude, a notification, the widget) leaves its [Ask] here instead of being lost; the app shows it
 * while it is open, and „פתח והוסף“ reopens [Ask.day] (its own change) and runs [Ask.then] — the same write again.
 * „ביטול“ drops the ask; what was being added stays where it came from (the Claude block, the photo, the favorite).
 */
@Singleton
class DayLockAsks
    @Inject
    constructor() {
        /** A write waiting for [day] to open; [then] is the write itself (or the screen it was going to). */
        class Ask(val day: String, val then: suspend () -> Unit)

        private val state = MutableStateFlow<Ask?>(null)
        val ask: StateFlow<Ask?> = state.asStateFlow()

        fun post(ask: Ask) {
            state.value = ask
        }

        /** The answered ask (null when another one replaced it or none was open). */
        fun take(): Ask? = state.getAndUpdate { null }

        fun cancel() {
            state.value = null
        }
    }
