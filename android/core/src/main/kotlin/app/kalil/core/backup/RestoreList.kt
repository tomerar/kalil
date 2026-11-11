package app.kalil.core.backup

import java.time.OffsetDateTime

/**
 * T462 (DR-08): the order of Settings › Backups › Restore from folder. Every backup is listed newest `exportedAt`
 * first; the same export twice (today's daily file = the latest file: same checksum and exportedAt) is listed once,
 * where it came first; the newest one this app can restore is pre-selected — a newer-format file is listed but never
 * chosen.
 */
object RestoreList {
    /** One backup file: [key] names it, [checksum] (envelope) finds the same content under another name. */
    data class Entry(val key: String, val exportedAtMillis: Long, val newerFormat: Boolean, val checksum: String?)

    /** Newest first; equal times keep the given order (the caller lists latest, daily, previous, safety). */
    fun order(entries: List<Entry>): List<Entry> {
        val seen = mutableSetOf<Pair<String, Long>>()
        return entries.filter { e -> e.checksum == null || seen.add(e.checksum to e.exportedAtMillis) }
            .sortedByDescending { it.exportedAtMillis }
    }

    /** The key to pre-select in an [order]ed list: its first restorable entry; null = nothing can be restored. */
    fun preselect(ordered: List<Entry>): String? = ordered.firstOrNull { !it.newerFormat }?.key

    /** `exportedAt` (ISO-8601 with an offset) as epoch millis; unreadable = oldest of all. */
    fun millis(exportedAt: String): Long =
        runCatching { OffsetDateTime.parse(exportedAt).toInstant().toEpochMilli() }.getOrDefault(Long.MIN_VALUE)
}
