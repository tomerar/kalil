package app.kalil.claude

import android.content.Context
import androidx.work.WorkManager
import app.kalil.core.model.AiStatus
import app.kalil.data.repo.FoodRepository
import app.kalil.data.secrets.SecretStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * D-52 / T354, once per start (cheap, idempotent): in-app recognition is gone, so
 * - photos still waiting for analysis (≤ 1.2) become "enter manually" — the photo is kept, nothing is deleted;
 * - analysis work queued by ≤ 1.2 is cancelled (WorkManager tags every request with its worker class);
 * - the Google key is removed from the phone.
 */
@Singleton
class RecognitionRetired
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val food: FoodRepository,
        private val secrets: SecretStore,
    ) {
        suspend fun run() {
            runCatching { WorkManager.getInstance(context).cancelAllWorkByTag(ANALYZE_WORKER) }
            food.pending().forEach { e ->
                food.transaction {
                    val now =
                        food.get(e.entry.id)?.takeIf { it.entry.aiStatus == AiStatus.PENDING } ?: return@transaction
                    // SM-F-15: the one sweep rule lives in :core (also run after every restore).
                    val swept = app.kalil.core.food.AiStatusTransitions.sweep(now.entry.aiStatus)
                    food.save(now.entry.copy(aiStatus = swept), now.items)
                }
            }
            secrets.forgetRetired()
        }

        private companion object {
            const val ANALYZE_WORKER = "app.kalil.work.AnalyzeWorker"
        }
    }
