package app.kalil.core.backup

import app.kalil.core.model.Versioned

/**
 * Merge rule for restore-with-merge and sync (plan.md §1, contracts/backup-format.md):
 * per id, the record with the newer change time wins; a tombstone wins ties and beats any
 * edit older than the deletion; unknown ids are inserted.
 *
 * Change time = max(updatedAt, deletedAt) so a tombstone is never beaten by an older edit even
 * if its updatedAt was not bumped.
 */
object RecordMerger {
    /** Returns only the incoming records that must be written locally. */
    fun <T : Versioned> merge(local: List<T>, incoming: List<T>): List<T> {
        val localById = local.associateBy { it.id }
        val newestIncoming = incoming.groupBy { it.id }.mapValues { (_, copies) -> copies.reduce(::newer) }
        return newestIncoming.values.filter { candidate ->
            val current = localById[candidate.id]
            current == null || newer(current, candidate) === candidate && !sameVersion(current, candidate)
        }
    }

    /** The winner of two versions of the same record; [a] wins exact ties unless only [b] is a tombstone. */
    fun <T : Versioned> newer(a: T, b: T): T {
        val ta = changeTime(a)
        val tb = changeTime(b)
        return when {
            tb > ta -> b
            ta > tb -> a
            b.deletedAt != null && a.deletedAt == null -> b
            else -> a
        }
    }

    private fun changeTime(r: Versioned): Long = maxOf(r.updatedAt, r.deletedAt ?: Long.MIN_VALUE)

    private fun sameVersion(a: Versioned, b: Versioned) =
        changeTime(a) == changeTime(b) && (a.deletedAt == null) == (b.deletedAt == null)
}
