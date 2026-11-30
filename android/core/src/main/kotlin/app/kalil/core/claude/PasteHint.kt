package app.kalil.core.claude

/**
 * 007 T526 (FR-M17, A-22, R40): „הדבק“ is highlighted when Kalil opened Claude (the newest Snap, handoff or "copy
 * instructions" event) at most [WINDOW_MS] ago and the clipboard's *description* says text, not marked sensitive,
 * copied after that open. The clip itself is never read; a highlight is never a requirement to paste.
 */
object PasteHint {
    const val WINDOW_MS = 30L * 60_000

    /** What `ClipboardManager.primaryClipDescription` tells (no content). */
    data class Clip(val hasText: Boolean, val sensitive: Boolean, val copiedAt: Long?)

    private val OPENS = setOf(LoopEventType.SNAP_TAP, LoopEventType.HANDOFF_SENT, LoopEventType.COPY_INSTRUCTIONS)

    fun highlighted(events: List<LoopEvent>, clip: Clip?, now: Long): Boolean {
        val opened = events.filter { it.type in OPENS }.maxOfOrNull { it.at } ?: return false
        val fresh = now - opened in 0..WINDOW_MS
        val copiedAfter = clip?.copiedAt?.let { it >= opened } == true
        return fresh && clip != null && clip.hasText && !clip.sensitive && copiedAfter
    }
}
