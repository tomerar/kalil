package app.kalil.claude

import android.content.Context
import androidx.work.WorkManager
import app.kalil.data.secrets.SecretStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * D-52 / T354, once per start (cheap, idempotent): in-app recognition is gone, so
 * - analysis work queued by ≤ 1.2 is cancelled (WorkManager tags every request with its worker class);
 * - the Google key is removed from the phone.
 * 008 D-75: a PENDING entry is "a photo waiting for details" (snap now, detail later) — it is no longer swept.
 */
@Singleton
class RecognitionRetired
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val secrets: SecretStore,
    ) {
        suspend fun run() {
            runCatching { WorkManager.getInstance(context).cancelAllWorkByTag(ANALYZE_WORKER) }
            secrets.forgetRetired()
        }

        private companion object {
            const val ANALYZE_WORKER = "app.kalil.work.AnalyzeWorker"
        }
    }
