package app.kalil.ui.changes

/**
 * 011 review R11: one action per tap on the bar and the sheet. The same button turns from „בטל“ into the effect verb
 * once the journal re-emits, so a quick second tap would redo what the first undid (or revert it again and say
 * „נערך אחרי זה“). A tap is ignored while an action runs and for [windowMs] after it ended.
 */
internal class TapGuard(var windowMs: Long = WINDOW_MS) {
    private var busy = false
    private var endedAt: Long? = null

    /** True = act on this tap (main thread only: the view models' callers). */
    fun start(): Boolean {
        if (busy || endedAt?.let { now() - it < windowMs } == true) return false
        busy = true
        return true
    }

    fun end() {
        busy = false
        endedAt = now()
    }

    private fun now() = System.nanoTime() / NANOS_PER_MS

    private companion object {
        const val WINDOW_MS = 500L
        const val NANOS_PER_MS = 1_000_000L
    }
}
