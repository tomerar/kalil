package app.kalil.day

import app.kalil.core.day.DayEntry
import app.kalil.core.day.DayRowState
import app.kalil.core.day.SkippedSlots
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.repo.EntryWithItems

/** 008: a stored `day_status` row as `:core`'s day rules read it (FR-E41). */
fun DayStatusEntity.rowState(): DayRowState = DayRowState(state, SkippedSlots.decode(skippedSlots), markedComplete)

/** A live entry as the day rules read it; [photoMissing] = its photo file is gone (A-14). */
fun EntryWithItems.dayEntry(photoMissing: Boolean = false): DayEntry =
    DayEntry(entry.id, entry.mealSlot, entry.aiStatus, entry.photoPath != null, entry.loggedAt, photoMissing)

/** 008 A-4: the day's skipped meals that have no live entry ([liveSlots]) — "answered" for reminders and widgets. */
fun DayStatusEntity?.skippedWithout(liveSlots: Set<app.kalil.core.model.MealSlot>): Set<app.kalil.core.model.MealSlot> =
    this?.takeIf { it.deletedAt == null }?.let { SkippedSlots.decode(it.skippedSlots) - liveSlots }.orEmpty()
