package app.kalil.core.backup

import java.time.Instant
import java.time.ZoneId

/** 014 T678 (FR-V24, A-25): what More's backup row says. [broken] = Today's banner would show ([BackupAge.broken]). */
sealed interface BackupLine {
    val broken: Boolean get() = false

    /** No folder chosen, or the last backup failed: the banner's „הגיבוי נעצר“. */
    data object Paused : BackupLine {
        override val broken get() = true
    }

    /** It silently stopped [days] whole days ago (at least 1). */
    data class Stale(val days: Int) : BackupLine {
        override val broken get() = true
    }

    /** A folder, no backup yet: not a warning (1.9.3 rule). */
    data object Never : BackupLine

    /** Backed up today (the phone's date) at [at]. */
    data class Today(val at: Long) : BackupLine

    /** Backed up within the last day, before today's date. */
    data class Earlier(val at: Long) : BackupLine
}

object BackupRow {
    private const val DAY_MILLIS = 24 * 60 * 60_000L

    fun line(folderChosen: Boolean, failed: Boolean, lastBackupAt: Long?, nowMillis: Long, zone: ZoneId): BackupLine =
        when {
            // One rule with Today's banner (A-25, review PT-06): broken is decided there; the row only words it.
            BackupAge.broken(folderChosen, failed, lastBackupAt, nowMillis) ->
                if (!folderChosen || failed || lastBackupAt == null) {
                    BackupLine.Paused
                } else {
                    BackupLine.Stale(((nowMillis - lastBackupAt) / DAY_MILLIS).toInt().coerceAtLeast(1))
                }
            lastBackupAt == null -> BackupLine.Never
            date(lastBackupAt, zone) == date(nowMillis, zone) -> BackupLine.Today(lastBackupAt)
            else -> BackupLine.Earlier(lastBackupAt)
        }

    private fun date(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
