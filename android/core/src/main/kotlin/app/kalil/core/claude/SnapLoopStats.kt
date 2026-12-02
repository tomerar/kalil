package app.kalil.core.claude

/** 005 T473 (D-63): what Kalil sees of the photo loop — its own taps and the moments in between. */
enum class LoopEventType(val code: Char) {
    /** Snap (any entry: + sheet, Add-food chip, reminder, widget). */
    SNAP_TAP('S'),

    /** צלם / מהגלריה in the handoff sheet. */
    SOURCE_PICK('P'),

    /** "שלח ל-Claude" reached Claude (or the share sheet). */
    HANDOFF_SENT('H'),

    /** "לא עבד? העתק הוראות" — the 1.4.1 route, tapped. */
    COPY_INSTRUCTIONS('C'),

    /** A fresh `kalil` block arrived (Share, the clipboard banner or paste). */
    ANSWER_IMPORTED('A'),

    /** Confirm of a **new** Claude meal (a D-59 update by ref is not one). */
    SAVED('V'),

    /** The craving sheet, opened by his tap (never the automatic check-in reopen). */
    CRAVING_OPEN('K'),

    /** 008 FR-E27 (A-12): „שלח הכל ל-Claude“ — a round of [LoopEvent.count] photos left Kalil. */
    ROUND_SENT('R'),
}

/** [count]: how many photos a [LoopEventType.ROUND_SENT] held (1 for every other event). */
data class LoopEvent(val type: LoopEventType, val at: Long, val count: Int = 1)

/** How the photo got into Claude: Kalil sent it (handoff) or the 1.4.1 copy-and-open route (clipboard). */
enum class LoopRoute { HANDOFF, CLIPBOARD }

/** One measured loop: Snap → … → saved (A-10 rule 4). */
data class LoopRecord(val start: Long, val durationMs: Long, val route: LoopRoute, val kalilEvents: Int)

/**
 * 005 T473 (FR-P04, A-10): pure loop statistics. A loop opens at a `snap_tap` and closes at a `saved` within
 * [WINDOW_MS] (`ClaudeMealInbox.HINT_MS`); at most one is open, and a second Snap counts as an event of it until an
 * import, a send or a copy (rule 1, amended by R1-02: after those a Snap starts a new loop). An
 * older open loop, a negative duration (clock moved back) or a `saved` with no open loop is dropped (rules 2–3). Kalil
 * events are the Kalil-side actions from Snap to saved (rule 5); camera and Claude taps are the owner's (M-LOOP). The
 * median and the last seven are per route (rule 6). Craving opens never belong to a loop (rule 7). The device keeps the
 * last [MAX_EVENTS] (rule 8).
 */
object SnapLoopStats {
    /** 3 h — also the app's `ClaudeMealInbox.HINT_MS`, which is defined as this constant (D5-03). */
    const val WINDOW_MS = 3 * 60 * 60_000L
    const val MAX_EVENTS = 200
    private const val LAST = 7
    private const val DAY_MS = 24 * 60 * 60_000L
    private const val CRAVING_DAYS = 7
    private const val MINUTE_MS = 60_000L
    private const val SECOND_MS = 1_000L

    /**
     * R2-03: a time-ordered insert — each record is its own launch, so a write can land after a later event's; it
     * goes after every event stamped at or before it (equal stamps keep the order they were written in).
     */
    fun append(events: List<LoopEvent>, event: LoopEvent): List<LoopEvent> {
        val at = events.indexOfLast { it.at <= event.at } + 1
        return (events.subList(0, at) + event + events.subList(at, events.size)).takeLast(MAX_EVENTS)
    }

    fun loops(events: List<LoopEvent>): List<LoopRecord> {
        val out = mutableListOf<LoopRecord>()
        var open: Open? = null
        for (e in events.filter { it.type != LoopEventType.CRAVING_OPEN }) { // rule 7
            if (open != null && e.at - open.start > WINDOW_MS) open = null // rule 3: an orphan is dropped
            open = when (e.type) {
                // rule 1 (amended by R1-02): a repeat Snap counts in the open loop only before anything left
                // Kalil; after an import, a send or a copy the old loop was abandoned and this Snap starts a new one.
                LoopEventType.SNAP_TAP -> open?.takeUnless { it.handedOver }?.plus(e) ?: Open(e.at)
                LoopEventType.SAVED -> {
                    // rule 2: nothing open → ignored; rule 3: a negative or too long loop is dropped
                    val duration = open?.let { e.at - it.start }
                    if (open != null && duration != null && duration in 0..WINDOW_MS) {
                        out += LoopRecord(open.start, duration, open.route, open.events + 1)
                    }
                    null
                }
                else -> open?.plus(e)
            }
        }
        return out
    }

    fun median(loops: List<LoopRecord>, route: LoopRoute): Long? {
        val d = loops.filter { it.route == route }.map { it.durationMs }.sorted()
        if (d.isEmpty()) return null
        val mid = d.size / 2
        return if (d.size % 2 == 1) d[mid] else (d[mid - 1] + d[mid]) / 2
    }

    /** Newest first. */
    fun lastSeven(loops: List<LoopRecord>, route: LoopRoute): List<LoopRecord> =
        loops.filter { it.route == route }.takeLast(LAST).reversed()

    fun cravings(events: List<LoopEvent>, now: Long): Int =
        events.count { it.type == LoopEventType.CRAVING_OPEN && now - it.at in 0..CRAVING_DAYS * DAY_MS }

    fun encode(events: List<LoopEvent>): String = events.joinToString(",") { e ->
        "${e.type.code}@${e.at}" + if (e.count != 1) "#${e.count}" else ""
    }

    fun decode(text: String?): List<LoopEvent> = text.orEmpty().split(',').mapNotNull { part ->
        val type = LoopEventType.entries.firstOrNull { "${it.code}@" == part.take(2) }
        val (at, count) = part.drop(2).split('#').let { it[0].toLongOrNull() to (it.getOrNull(1)?.toIntOrNull() ?: 1) }
        if (type != null && at != null) LoopEvent(type, at, count) else null
    }

    fun minutesSeconds(ms: Long): Pair<Int, Int> = (ms / MINUTE_MS).toInt() to ((ms % MINUTE_MS) / SECOND_MS).toInt()

    /**
     * A-1: the plain-text report he shares on his tap. Data, not copy: the same English words in every language, so
     * whoever reads it (the owner, a builder, Claude) reads the same thing.
     */
    fun report(events: List<LoopEvent>, now: Long, handoffWorked: Boolean?, handoffOn: Boolean): String {
        val loops = loops(events)
        return buildString {
            appendLine("Kalil — Snap loop (on this phone only)")
            appendLine("handoff experiment: ${if (handoffOn) "on" else "off"}")
            appendLine("did it work: ${handoffWorked?.let { if (it) "yes" else "no" } ?: "not asked"}")
            for (route in LoopRoute.entries) {
                val name = route.name.lowercase()
                val count = loops.count { it.route == route }
                val median = median(loops, route)
                if (median == null) {
                    appendLine("$name: no loops yet")
                } else {
                    appendLine("$name: usually ${clock(median)} ($count loop${if (count == 1) "" else "s"})")
                    lastSeven(loops, route).forEach {
                        appendLine("  ${clock(it.durationMs)} · ${it.kalilEvents} Kalil events")
                    }
                }
            }
            appendLine("craving opens, last 7 days: ${cravings(events, now)}")
            append("events kept: ${events.size} of $MAX_EVENTS")
        }
    }

    private val HANDED_OVER =
        setOf(
            LoopEventType.ANSWER_IMPORTED,
            LoopEventType.HANDOFF_SENT,
            LoopEventType.COPY_INSTRUCTIONS,
            LoopEventType.ROUND_SENT,
        )

    private fun clock(ms: Long): String = minutesSeconds(ms).let { (m, s) -> "%d:%02d".format(m, s) }

    private data class Open(
        val start: Long,
        val events: Int = 1,
        val route: LoopRoute = LoopRoute.CLIPBOARD,
        /** An import, a send or a copy happened: the Snap part of this loop is over (rule 1, R1-02). */
        val handedOver: Boolean = false,
    ) {
        fun plus(e: LoopEvent): Open = copy(
            events = events + 1,
            handedOver = handedOver || e.type in HANDED_OVER,
            route = when (e.type) {
                LoopEventType.HANDOFF_SENT -> LoopRoute.HANDOFF
                LoopEventType.COPY_INSTRUCTIONS -> LoopRoute.CLIPBOARD
                else -> route
            },
        )
    }
}
