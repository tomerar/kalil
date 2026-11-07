package app.kalil.core.model

/**
 * Common columns of every stored record (data-model.md › Conventions). Merge-safe backup and
 * restore rely on them: newer [updatedAt] wins; a tombstone ([deletedAt]) wins over older edits.
 */
interface Versioned {
    val id: String
    val createdAt: Long
    val updatedAt: Long
    val deletedAt: Long?
}
