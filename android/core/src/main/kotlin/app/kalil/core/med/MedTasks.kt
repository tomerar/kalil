package app.kalil.core.med

import app.kalil.core.notify.NotificationGate
import app.kalil.core.reminders.QuietHours
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** One task as the list orders it (FR-RX60). */
data class TaskRow(val id: String, val dueDay: LocalDate?, val createdAt: Long, val doneAt: Long?)

/** 009 T563/T571 (FR-RX61, RX62; A-4): when a medical task reminds, and its next repeat. */
object MedTasks {
    private const val MINUTES_PER_HOUR = 60

    /** FR-RX61: the reminder's default time, 09:00. */
    const val DEFAULT_REMIND_MIN = 9 * 60

    /** FR-RX62: „חוזר כל 1 · 3 · 6 · 12 חודשים“. */
    val REPEAT_MONTHS = listOf(1, 3, 6, 12)

    /** FR-RX60: done tasks listed at the bottom. */
    const val DONE_KEPT = 10

    /** FR-RX60: dated by date, then undated (newest first), done at the bottom (newest first, the last [DONE_KEPT]). */
    fun order(rows: List<TaskRow>): List<TaskRow> {
        val (done, open) = rows.partition { it.doneAt != null }
        val dated = open.filter {
            it.dueDay != null
        }.sortedWith(compareBy<TaskRow> { it.dueDay }.thenBy { it.createdAt })
        val undated = open.filter { it.dueDay == null }.sortedByDescending { it.createdAt }
        return dated + undated + done.sortedByDescending { it.doneAt }.take(DONE_KEPT)
    }

    /**
     * [daysBefore] days before [dueDay] at [atMin] (local wall time, DST-safe); a time inside quiet hours is planned at
     * their end — so the gate never holds medication text.
     */
    fun reminderAt(dueDay: LocalDate, daysBefore: Int, atMin: Int, zone: ZoneId, quiet: QuietHours): Long {
        val wall = dueDay.minusDays(daysBefore.toLong())
            .atTime(LocalTime.of(atMin / MINUTES_PER_HOUR, atMin % MINUTES_PER_HOUR))
        val at = ZonedDateTime.ofLocal(wall, zone, null).toInstant().toEpochMilli()
        return if (quiet.contains(atMin)) NotificationGate.quietEnd(at, zone, quiet) else at
    }

    /**
     * „מחר“ on a task reminder (R2, A-4): the same wall time a day later (DST-safe); a time inside quiet hours is moved
     * to their end, exactly like [reminderAt] — the gate never drops it.
     */
    fun tomorrow(now: Long, zone: ZoneId, quiet: QuietHours): Long {
        val next = java.time.Instant.ofEpochMilli(now).atZone(zone).plusDays(1)
        val at = next.toInstant().toEpochMilli()
        val minute = next.hour * MINUTES_PER_HOUR + next.minute
        return if (quiet.contains(minute)) NotificationGate.quietEnd(at, zone, quiet) else at
    }

    /** FR-RX62: „חוזר כל N חודשים“ — the date moved by whole months (the 31st clamps to the month's end). */
    fun repeat(dueDay: LocalDate, months: Int): LocalDate = dueDay.plusMonths(months.toLong())
}
