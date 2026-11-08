package app.kalil.sync

import app.kalil.R

/** 003 FR-E10 (U-S-07): every sync error gets its own plain message — the feed and Settings say the same. */
fun syncErrorText(code: String): Int = when (code) {
    SyncService.ERROR_UNAUTHORIZED -> R.string.sync_error_token
    SyncService.ERROR_REPO_NOT_FOUND -> R.string.sync_error_repo
    SyncService.ERROR_REMOTE_EXISTS -> R.string.sync_error_remote_exists
    else -> R.string.sync_error_offline
}
