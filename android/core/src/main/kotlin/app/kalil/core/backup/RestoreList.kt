package app.kalil.core.backup

import java.time.OffsetDateTime

/**
 * T462 (DR-08): the order of Settings › Backups › Restore from folder. Every backup is listed newest `exportedAt`
 * first; the same export twice (today's daily file = the latest file: same checksum and exportedAt) is listed once,
 * where it came first; the newest regular backup this app can restore is pre-selected (V1-06) — a newer-format file
 * is listed but never chosen, and a safety or earlier copy only when nothing else can be restored.
 */
object RestoreList {
    /**
     * V1-06: what a file is. [REGULAR] = an app's latest or daily backup; [EARLIER] = a `kalil-previous-*` copy kept
     * when another install took over the folder; [SAFETY] = the data as it was just before a Replace restore.
     */
    enum class Kind { REGULAR, EARLIER, SAFETY }

    /** One backup file: [key] names it, [checksum] (envelope) finds the same content under another name. */
    data class Entry(
        val key: String,
        val exportedAtMillis: Long,
        val newerFormat: Boolean,
        val checksum: String?,
        val kind: Kind = Kind.REGULAR,
        /** BUG-178: who wrote it (envelope `appId` / `installId`); null = not known (older files). */
        val appId: String? = null,
        val installId: String? = null,
    )

    /** Newest first; equal times keep the given order (the caller lists latest, daily, previous, safety). */
    fun order(entries: List<Entry>): List<Entry> {
        val seen = mutableSetOf<Pair<String, Long>>()
        return entries.filter { e -> e.checksum == null || seen.add(e.checksum to e.exportedAtMillis) }
            .sortedByDescending { it.exportedAtMillis }
    }

    /**
     * The key to pre-select in an [order]ed list: its first restorable [Kind.REGULAR] entry, else its first
     * restorable one (only copies there); null = nothing can be restored. 012 A-2 (e): with [atOrBefore] (the time
     * the database was found damaged), only backups exported at or before it can be pre-selected. BUG-178: with
     * [appId] / [installId], this install's own files win, then this app's, and another app's only when none is ours.
     */
    fun preselect(
        ordered: List<Entry>,
        atOrBefore: Long? = null,
        appId: String? = null,
        installId: String? = null,
    ): String? {
        val ok = ordered.filterNot { it.newerFormat }.filter { atOrBefore == null || it.exportedAtMillis <= atOrBefore }
        // A REGULAR backup of any owner beats a safety copy: the owner tiers apply inside REGULAR first (review R1).
        return (owned(ok.filter { it.kind == Kind.REGULAR }, appId, installId) ?: owned(ok, appId, installId))?.key
    }

    private fun owned(pool: List<Entry>, appId: String?, installId: String?): Entry? {
        val ours = pool.filter { appId != null && it.appId == appId }
        val mine = ours.filter { installId != null && it.installId == installId }
        return mine.firstOrNull() ?: ours.firstOrNull() ?: pool.firstOrNull()
    }

    /** `exportedAt` (ISO-8601 with an offset) as epoch millis; unreadable = oldest of all. */
    fun millis(exportedAt: String): Long =
        runCatching { OffsetDateTime.parse(exportedAt).toInstant().toEpochMilli() }.getOrDefault(Long.MIN_VALUE)
}
