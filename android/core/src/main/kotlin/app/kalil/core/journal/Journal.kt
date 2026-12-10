package app.kalil.core.journal

import kotlinx.serialization.Serializable

// 011 change journal (FR-H40, D-88, data-model §1). Stored by name in Room and in summaryJson: never rename or remove
// a constant; add new ones at the end only.

/** The area a change belongs to: drives the filters, the 🕒 per area and the P13 gate (MED). */
@Serializable
enum class Area { FOOD, WATER, WEIGHT, MOVEMENT, DAY, MED }

/** What the user did. DAY = day-state changes (close, reopen, skipped meal, fast). REVERT = an undo or a redo. */
@Serializable
enum class Kind { ADD, EDIT, MOVE, COPY, DELETE, DAY, REVERT }

/** Who made the change (FR-H47). Only APP changes take the change bar (A-12, round 5 Q1). */
@Serializable
enum class Source { APP, NOTIFICATION, CLAUDE, HEALTH_CONNECT, WIDGET, SHORTCUT }

/**
 * A-2: how a journal row is reverted. ROW = before/after snapshot with a content precondition; TOUCH = bookkeeping
 * only (recorded, never checked or reverted); DELTA = a side-effect counter (library use counts) reverted as an
 * inverse.
 */
enum class Role { ROW, TOUCH, DELTA }

/** The day-state change a DAY group made (data-model §2). */
@Serializable
enum class DayAction { CLOSE, REOPEN, SKIP_MEAL, UNSKIP_MEAL, CHECK_IN, FAST }

/** 011 T613 (A-19): which medication record a MED change touched — its sentence names the part, never a dose. */
@Serializable
enum class MedPart {
    DOSE,
    SIDE_EFFECT,
    TASK,

    /** 016 A-8: a medication row (add, edit, end) — its name only (D-80). */
    MEDICATION,

    /** 016 A-8: a hunger answer (FR-MA82). */
    HUNGER,

    /** 016 A-8: the supply count (FR-MA64). */
    SUPPLY,
}

/** One touched data row: its table and primary key. */
data class RowKey(val table: String, val rowId: String)
