package app.kalil.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.kalil.backup.BackupErrorCode
import app.kalil.backup.BackupOutcome
import app.kalil.backup.BackupService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Writes the L2 folder backup (T030). Retries a few times on failure; the error shows on Today. */
@HiltWorker
class BackupWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val backup: BackupService,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result = when (backup.backUpToFolder()) {
            is BackupOutcome.Written, BackupOutcome.NoFolder -> Result.success()
            // G3 / SM-D-08: he must act first (choose, confirm, update Kalil); retrying would only fail again.
            BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA),
            BackupOutcome.Failed(BackupErrorCode.INTEGRITY_PAUSED),
            BackupOutcome.Failed(BackupErrorCode.NEWER_FORMAT_IN_FOLDER),
            -> Result.success()
            is BackupOutcome.Failed -> if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }

        companion object {
            const val MAX_RETRIES = 3
        }
    }
