package app.kalil.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.kalil.food.AnalysisService
import app.kalil.food.AnalyzeOutcome
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Analyses one PENDING entry (T044); network-constrained, exponential backoff on quota/errors. */
@HiltWorker
class AnalyzeWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val analysis: AnalysisService,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val id = inputData.getString(ENTRY_ID) ?: return Result.failure()
            // Unexpected errors (IO, database) retry with backoff instead of failing forever.
            val outcome = runCatching { analysis.analyze(id) }.getOrDefault(AnalyzeOutcome.Retry)
            return when (outcome) {
                AnalyzeOutcome.Done, AnalyzeOutcome.Stop -> Result.success()
                AnalyzeOutcome.Retry -> Result.retry()
            }
        }

        companion object {
            const val ENTRY_ID = "entryId"
        }
    }
