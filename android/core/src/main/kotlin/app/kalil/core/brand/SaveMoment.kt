package app.kalil.core.brand

import app.kalil.core.journal.Area
import app.kalil.core.journal.DayAction
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source

/**
 * 014 T671 (FR-V40, D-105): what a save gets besides the change bar — the FAB's „+“ → ✓ ([fab]) and the header
 * bubble's one-shot ([bubble]). Count-ups and ring refills are not here: they follow the data on screen. The moment
 * writes nothing and adds no haptic (the save already plays its one CONFIRM).
 */
data class SaveMomentEffects(val fab: Boolean, val bubble: BubbleEvent?)

/** The FR-V40 write-kind table (test-first, `SaveMomentTest`). SC-V5: no value is an input. */
object SaveMoments {
    /** A logging save (food, „כרגיל“, quick calories, Claude import, water, weigh-in, workout). */
    val LOGGED = SaveMomentEffects(fab = true, bubble = BubbleEvent.Saved)

    /** The day was closed. */
    val CLOSED = SaveMomentEffects(fab = false, bubble = BubbleEvent.DayClosed)

    /** A-5 (D-88): a fast started or ended from its own controls — not journaled, so the hop only. */
    val FAST = SaveMomentEffects(fab = false, bubble = BubbleEvent.Saved)

    private val LOGGING_AREAS = setOf(Area.FOOD, Area.WATER, Area.WEIGHT, Area.MOVEMENT)

    /**
     * The moment for a journaled change, or null: edits, moves, deletes, undo/redo and every other day action only
     * get the count-ups the data plays; medication writes get none (P13); a change from outside the app (a
     * notification, a widget, Claude, Health Connect, a shortcut) gets none — as the change bar (A-12).
     */
    fun of(kind: Kind, area: Area, source: Source, dayAction: DayAction?): SaveMomentEffects? = when {
        source != Source.APP -> null
        (kind == Kind.ADD || kind == Kind.COPY) && area in LOGGING_AREAS -> LOGGED
        kind == Kind.DAY && dayAction == DayAction.CLOSE -> CLOSED
        else -> null
    }
}
