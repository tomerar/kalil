package app.kalil.data.repo

/**
 * DR-04 (FR-008): deleted rows stay recoverable for this many days in "Recently deleted".
 * Tombstones are kept afterwards too (D-40) — they are only no longer listed.
 */
const val RECENTLY_DELETED_DAYS = 30L

/** The first moment still listed in "Recently deleted". */
fun recentlyDeletedSince(nowMillis: Long): Long = nowMillis - RECENTLY_DELETED_DAYS * MILLIS_PER_DAY

/**
 * G20: a restore is a new change — its updatedAt is now, and always later than the tombstone's own
 * updatedAt (a clock that went back must not make sync/merge see the restore as older).
 */
fun restoredAt(nowMillis: Long, updatedAt: Long): Long = maxOf(nowMillis, updatedAt + 1)

private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000
