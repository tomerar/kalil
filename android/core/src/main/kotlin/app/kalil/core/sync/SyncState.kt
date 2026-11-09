package app.kalil.core.sync

/**
 * GitHub sync state (D-54, R3). Derived from saved inputs on every read, never stored: a pull can never hide the
 * Restore/Replace choice (SM-D-05), and a token that cannot be decrypted is never shown as set (SM-D-06).
 */
sealed interface SyncState {
    /** No repository chosen. */
    data object NotConfigured : SyncState

    /** A repository is set but the token is missing or cannot be decrypted (e.g. after a reinstall). */
    data object TokenMissing : SyncState

    /** Repository and token are fine, but this phone has not adopted this repository yet: Restore or Replace. */
    data object NeedsChoice : SyncState

    /** This phone owns the repository: push and pull may write. */
    data object Adopted : SyncState

    /** Only an adopted phone pushes or writes pull steps (R3). */
    val canWrite: Boolean get() = this == Adopted

    companion object {
        /**
         * [repoSet] a repository name is saved; [tokenDecryptable] the token exists and decrypts (`get() != null`);
         * [adoptedForRepo] this install adopted exactly this repository. Whether the remote already holds data plays
         * no part: the choice depends only on adoption (SM-D-05).
         */
        fun derive(repoSet: Boolean, tokenDecryptable: Boolean, adoptedForRepo: Boolean): SyncState = when {
            !repoSet -> NotConfigured
            !tokenDecryptable -> TokenMissing
            adoptedForRepo -> Adopted
            else -> NeedsChoice
        }
    }
}
