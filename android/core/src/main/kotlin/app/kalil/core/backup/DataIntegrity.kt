package app.kalil.core.backup

/**
 * R05 startup/backup integrity check: live row counts compared with the last good backup. A table
 * that had real data and is now empty, or a total that fell below half, is "suspicious" — the
 * automatic backup then pauses so a broken database can never replace the good copy.
 */
object DataIntegrity {
    /** Below this many rows a table is too young to judge. */
    const val MIN_ROWS = 10
    private const val MIN_SHARE = 0.5

    fun suspicious(lastBackup: Map<String, Int>, now: Map<String, Int>): Boolean {
        val emptied = lastBackup.any { (table, n) -> n >= MIN_ROWS && (now[table] ?: 0) == 0 }
        val before = lastBackup.values.sum()
        val after = lastBackup.keys.sumOf { now[it] ?: 0 }
        return emptied || (before >= MIN_ROWS * 2 && after < before * MIN_SHARE)
    }
}

/** R06: a backup older than a day means it silently stopped (permission lost, folder gone). */
object BackupAge {
    const val MAX_AGE_MILLIS = 24 * 60 * 60_000L

    fun stale(lastBackupAt: Long?, nowMillis: Long): Boolean =
        lastBackupAt != null && nowMillis - lastBackupAt > MAX_AGE_MILLIS
}

/**
 * R07: meal photos on the phone. Kept forever unless the owner picks a limit; old photos are only
 * removed after a folder backup that mirrors photos succeeded (so a copy exists). Data is never removed.
 */
object PhotoRetention {
    const val WARN_BYTES = 1024L * 1024 * 1024
    val CHOICES: List<Int?> = listOf(null, 365, 180)
    private const val DAY_MILLIS = 24 * 60 * 60_000L

    fun expired(lastModified: Long, nowMillis: Long, keepDays: Int?): Boolean =
        keepDays != null && nowMillis - lastModified > keepDays * DAY_MILLIS

    fun warn(usedBytes: Long): Boolean = usedBytes >= WARN_BYTES
}
