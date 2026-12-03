package app.kalil.core.med

import app.kalil.core.notify.NotificationGate
import app.kalil.core.reminders.QuietHours
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** 009 T563/T571 (FR-RX61, RX62; A-4): when a medical task reminds, and its next repeat. */
object MedTasks {
    private const val MINUTES_PER_HOUR = 60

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

    /** FR-RX62: „חוזר כל N חודשים“ — the date moved by whole months (the 31st clamps to the month's end). */
    fun repeat(dueDay: LocalDate, months: Int): LocalDate = dueDay.plusMonths(months.toLong())
}
