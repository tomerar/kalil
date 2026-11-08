package app.kalil.core.claude

/**
 * Is a Claude correction about a meal stale (the meal changed after Claude read it)? (QA F07 M1, A3)
 *
 * With `basedOn.entryUpdatedAt` (contract 2026-11-08) the answer is exact: stale iff the meal's
 * current updatedAt differs. Without it (older messages), the import time is the only clue: Claude reads
 * an export up to one review cycle older, so an edit within [REVIEW_LAG] before the import counts as
 * a change — except changes in the first [SETTLE] after logging (AI analysis, the review screen), which
 * are the meal Claude saw. At worst the owner reviews one proposal in the feed.
 */
object CorrectionStaleness {
    const val REVIEW_LAG = 90 * 60_000L
    const val SETTLE = 10 * 60_000L

    /** [lastChange] = the newest updatedAt of the entry and its items. */
    data class Meal(val createdAt: Long, val updatedAt: Long, val lastChange: Long)

    fun isStale(meal: Meal, basedOnUpdatedAt: Long?, importedAt: Long): Boolean =
        if (basedOnUpdatedAt != null) {
            meal.updatedAt != basedOnUpdatedAt
        } else {
            meal.lastChange > meal.createdAt + SETTLE && meal.lastChange > importedAt - REVIEW_LAG
        }
}
