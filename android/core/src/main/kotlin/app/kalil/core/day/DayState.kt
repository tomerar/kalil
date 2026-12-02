package app.kalil.core.day

import app.kalil.core.habits.WindowSpec
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot

/**
 * 008 FR-E40 (D-72): the state a day was closed with, stored by name in `day_status.state` (schema 4). Never rename
 * or remove a constant; add new ones at the end only (an unknown name restores as no state, A-10).
 */
enum class DayStateKind { COMPLETE, PARTIAL, FASTED }

/** FR-E41: how a day reads — nothing yet, something logged and not closed, or the state it was closed with. */
enum class DayKind { NONE, OPEN, COMPLETE, PARTIAL, FASTED }

/** The stored `day_status` row as `:core` sees it ([skipped] already decoded). */
data class DayRowState(val state: DayStateKind?, val skipped: Set<MealSlot>, val markedComplete: Boolean)

/** One live food entry of the day, as the day's reading needs it. */
data class DayEntry(
    val id: String,
    val slot: MealSlot,
    val aiStatus: AiStatus,
    val hasPhoto: Boolean,
    val loggedAt: Long,
    /** A-14: the entry has a photo path but the file is gone (a restore without the photos). */
    val photoMissing: Boolean = false,
)

/** A photo that still needs details (FR-E02, D-75): see [DayState.waitingPhoto]. */
data class PendingPhoto(val id: String, val slot: MealSlot, val loggedAt: Long, val photoMissing: Boolean)

/** FR-E41: the one reading of a day used by Today, History, the close-day sheet, the target and the export. */
data class DayReading(
    val kind: DayKind,
    /** The effective state (A-4: a FASTED row on a day with food reads as no state). */
    val state: DayStateKind?,
    /** FR-E01: the meals with nothing logged, in window order. */
    val open: List<MealSlot>,
    /** A-4: the stored skips minus the slots that have a live entry. */
    val skipped: Set<MealSlot>,
    /** FR-E02: oldest first. */
    val pendingPhotos: List<PendingPhoto>,
) {
    /** "Logged or effectively skipped" (A-4): the slots no reader should ask about any more. */
    fun answered(logged: Set<MealSlot>): Set<MealSlot> = logged + skipped
}

/** FR-E40: the `skippedSlots` column codec — sorted slot names, comma-separated; "" = none. */
object SkippedSlots {
    fun encode(slots: Set<MealSlot>): String = slots.sortedBy { it.ordinal }.joinToString(",") { it.name }

    /** Unknown names (a later Kalil) and duplicates are dropped, never fail. */
    fun decode(text: String): Set<MealSlot> = text.split(',')
        .mapNotNull { name -> MealSlot.entries.firstOrNull { it.name == name.trim() } }
        .toSet()
}

object DayState {
    /** NC-3 (a): snack is an open meal only when he snacked on at least this many of the 7 days before. */
    const val SNACK_DAYS = 3

    /**
     * T555 R10/D8-10: the logical day starts at 04:00 for the day rules (no setting changes it today) — the one
     * constant CloseDaySource, MorningSource and [of] use.
     */
    const val DAY_START_MIN = app.kalil.core.logicalday.LogicalDay.DEFAULT_DAY_START_HOUR * 60
    private const val DAY = 24 * 60

    /** A minute of the clock as a minute of the logical day: 00:30 → 24:30, so after-midnight windows sort last. */
    fun rel(minute: Int): Int = Math.floorMod(minute - DAY_START_MIN, DAY) + DAY_START_MIN

    /**
     * FR-E02, D-75 (T555 D8-03, architect): the one "a photo waiting for details" rule — PENDING or FAILED with a
     * photo.
     * A ≤ 1.2 PROPOSED photo has proposed numbers and its own REVIEW badge, so it is **not** waiting (1.6 behaviour).
     * Every reader, writer and query uses this ([PHOTO_WAITING_SQL] in Room queries).
     */
    val PHOTO_WAITING = setOf(AiStatus.PENDING, AiStatus.FAILED)

    /** [PHOTO_WAITING] as an SQL list for `aiStatus IN …` (a test keeps the two equal). */
    const val PHOTO_WAITING_SQL = "('PENDING', 'FAILED')"

    fun waitingPhoto(aiStatus: AiStatus, hasPhoto: Boolean): Boolean = hasPhoto && aiStatus in PHOTO_WAITING

    /**
     * FR-E41: [entries] are the day's live entries; [nowMin] is the minute of today's logical day (null = an earlier
     * day, every window has started); [snackDays] = days among the 7 before with a SNACK entry.
     */
    fun of(
        row: DayRowState?,
        entries: List<DayEntry>,
        windows: List<WindowSpec>,
        nowMin: Int?,
        snackDays: Int,
    ): DayReading {
        val withEntry = entries.map { it.slot }.toSet()
        val skipped = row?.skipped.orEmpty() - withEntry
        val stored = row?.state ?: DayStateKind.COMPLETE.takeIf { row?.markedComplete == true }
        val state = if (stored == DayStateKind.FASTED && entries.isNotEmpty()) null else stored
        val answered = withEntry + skipped
        val now = nowMin?.let(::rel)
        val open = windows.sortedBy { rel(it.startMin) }
            .filter { w -> isOpen(w, now, answered, snackDays) }
            .map { it.slot }
            .distinct()
        val pending = entries.filter { waitingPhoto(it.aiStatus, it.hasPhoto) }
            .sortedBy { it.loggedAt }
            .map { PendingPhoto(it.id, it.slot, it.loggedAt, it.photoMissing) }
        val kind = when (state) {
            DayStateKind.COMPLETE -> DayKind.COMPLETE
            DayStateKind.PARTIAL -> DayKind.PARTIAL
            DayStateKind.FASTED -> DayKind.FASTED
            null -> if (entries.isNotEmpty() || skipped.isNotEmpty()) DayKind.OPEN else DayKind.NONE
        }
        return DayReading(kind, state, open, skipped, pending)
    }

    /**
     * FR-E01: a started window, not OTHER, no entry, not skipped; snack only when he usually snacks (NC-3). Both
     * minutes are counted from the day start (R10: a 00:30 window has not started at 10:00).
     */
    private fun isOpen(w: WindowSpec, nowMin: Int?, answered: Set<MealSlot>, snackDays: Int): Boolean =
        w.slot != MealSlot.OTHER &&
            (nowMin == null || rel(w.startMin) <= nowMin) &&
            w.slot !in answered &&
            (w.slot != MealSlot.SNACK || snackDays >= SNACK_DAYS)
}

/** FR-E60 (D-73): the one "logged day" rule — the chip, the bars, the weekly summary and History all use it. */
object LoggedDay {
    /**
     * Logged = a live entry (any aiStatus) eaten by [now], or a state, or a skip. Water alone never counts.
     * [entryTimes] are the `loggedAt` of the day's live entries.
     */
    fun isLogged(entryTimes: List<Long>, now: Long, row: DayRowState?): Boolean =
        entryTimes.any { it <= now } ||
            row?.state != null ||
            row?.markedComplete == true ||
            row?.skipped.orEmpty().isNotEmpty()
}
