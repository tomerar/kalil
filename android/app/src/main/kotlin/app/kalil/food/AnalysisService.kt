package app.kalil.food

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.AiStatsFile
import app.kalil.ai.FatalReason
import app.kalil.ai.FoodAnalysis
import app.kalil.ai.FoodRequest
import app.kalil.ai.LibraryHint
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.food.ItemFlag
import app.kalil.core.food.NutritionValidator
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.Language
import app.kalil.core.model.MealSlot
import app.kalil.data.dao.ProfileDao
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.work.AnalyzeWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** What the worker should do after one attempt. */
sealed interface AnalyzeOutcome {
    data object Done : AnalyzeOutcome

    /** Network/quota/rate limit — WorkManager retries with backoff; the entry stays PENDING. */
    data object Retry : AnalyzeOutcome

    /** Needs the owner (no key, AI off): stays PENDING; manual entry works meanwhile. */
    data object Stop : AnalyzeOutcome
}

/**
 * Photo/text analysis flow (T044): PENDING entry → AI proposal (PROPOSED) → owner confirms
 * (CONFIRMED). Proposals never count toward totals until confirmed (Constitution II).
 */
@Singleton
class AnalysisService
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val food: FoodRepository,
        private val photos: PhotoStore,
        private val library: LibraryRepository,
        private val ai: AiProvider,
        private val limiter: AiRateLimiter,
        private val profiles: ProfileDao,
        private val clock: DayClock,
        /** Re-audit E-02: a refused key is said on Today, not hidden behind "waiting for a connection". */
        private val settings: app.kalil.data.settings.SettingsStore? = null,
    ) {
        private companion object {
            const val MINUTES_PER_HOUR = 60

            /** Just under the review highlight threshold. */
            const val MISMATCH_CONFIDENCE = NutritionValidator.LOW_CONFIDENCE_BELOW - 0.01
        }

        suspend fun startPhoto(captured: File, slot: MealSlot?): String {
            val path = photos.keep(captured)
            return food.log(
                FoodSource.PHOTO,
                emptyList(),
                slot,
                photoPath = path,
                aiStatus = AiStatus.PENDING,
            ).also(::enqueue)
        }

        suspend fun startText(text: String, slot: MealSlot?): String {
            val id = food.log(FoodSource.TEXT, emptyList(), slot, aiStatus = AiStatus.PENDING)
            food.get(id)?.let { food.save(it.entry.copy(note = text.trim()), emptyList()) }
            return id.also(::enqueue)
        }

        /** Idempotent per entry (duplicate submissions share one unique work). */
        fun enqueue(entryId: String) {
            val request = OneTimeWorkRequestBuilder<AnalyzeWorker>()
                .setInputData(workDataOf(AnalyzeWorker.ENTRY_ID to entryId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("analyze-$entryId", ExistingWorkPolicy.KEEP, request)
        }

        /** After the owner adds a key or turns AI on: analyse everything still pending. */
        suspend fun retryPending() = food.pending().forEach { enqueue(it.entry.id) }

        suspend fun analyze(entryId: String): AnalyzeOutcome {
            val e = food.get(entryId)?.takeIf { it.entry.aiStatus == AiStatus.PENDING && it.entry.deletedAt == null }
                ?: return AnalyzeOutcome.Done
            val s = clock.stamp()
            if (limiter.tryAcquire(
                    s.epochMillis,
                    s.logicalDay,
                ) !is AiRateLimiter.Decision.Allowed
            ) {
                return AnalyzeOutcome.Retry
            }
            val photo = e.entry.photoPath?.let { photos.file(it) }?.takeIf(File::exists)?.readBytes()
            val text = e.entry.note.takeIf { e.entry.source == FoodSource.TEXT }
            if (photo == null && text.isNullOrBlank()) {
                applyResult(entryId, FoodAnalysis.Invalid("nothing to analyse"))
                return AnalyzeOutcome.Done
            }
            val request = FoodRequest(
                photoJpeg = photo,
                text = text,
                locale = if (profiles.get()?.language == Language.HE) "he-IL" else "en-US",
                mealSlot = e.entry.mealSlot,
                localTime = LogicalDay.minuteOfDay(e.entry.loggedAt, e.entry.tzOffsetMin).let {
                    "%02d:%02d".format(it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR)
                },
                hints = library.hints().map {
                    LibraryHint(it.id, it.name, it.servingGrams, it.kcalPerServing, it.proteinG, it.carbsG, it.fatG)
                },
            )
            val r = ai.analyzeFood(request)
            recordStats(s.logicalDay, r)
            noteProblem(r)
            return when (r) {
                is AiResult.Retryable -> AnalyzeOutcome.Retry
                is AiResult.Fatal -> AnalyzeOutcome.Stop
                is AiResult.Ok -> {
                    applyResult(entryId, r.value)
                    AnalyzeOutcome.Done
                }
            }
        }

        private suspend fun noteProblem(r: AiResult<FoodAnalysis>) {
            val store = settings ?: return
            when {
                r is AiResult.Ok -> if (store.current().aiProblem != null) store.setAiProblem(null)
                // G8: the kinds that need the owner get the Today banner with its fix; transient kinds just retry.
                r is AiResult.Fatal && r.reason in OWNER_FIXES -> store.setAiProblem(r.reason.name)
            }
        }

        /** R03: count answers vs failures (no key / AI off aren't failures of the service). */
        private fun recordStats(day: String, r: AiResult<FoodAnalysis>) {
            val noKeyOrOff = r is AiResult.Fatal && (r.reason == FatalReason.NO_KEY || r.reason == FatalReason.AI_OFF)
            if (!noKeyOrOff) AiStatsFile.record(context, day, ok = r is AiResult.Ok && r.value !is FoodAnalysis.Invalid)
        }

        /**
         * Writes the AI result only if the entry is STILL pending and not deleted — re-read inside
         * the transaction, because the owner may have entered it manually or deleted it while
         * Gemini was thinking (review P4 #1). The owner's own text/note is never replaced.
         */
        private suspend fun applyResult(entryId: String, analysis: FoodAnalysis) = food.transaction {
            val current = food.get(entryId) ?: return@transaction
            if (current.entry.aiStatus != AiStatus.PENDING || current.entry.deletedAt != null) return@transaction
            val now = clock.nowMillis()
            if (analysis is FoodAnalysis.Proposal && analysis.items.isNotEmpty()) {
                food.save(
                    current.entry.copy(aiStatus = AiStatus.PROPOSED),
                    analysis.items.map {
                        NewItem(
                            it.item.name,
                            it.item.grams,
                            it.item.kcal,
                            it.item.proteinG,
                            it.item.carbsG,
                            it.item.fatG,
                            ItemOrigin.AI,
                            // Contract: kcal and macros > 25 % apart → keep, but mark low confidence (F05 B5).
                            if (ItemFlag.MACRO_MISMATCH in it.flags) {
                                minOf(it.item.confidence ?: 1.0, MISMATCH_CONFIDENCE)
                            } else {
                                it.item.confidence
                            },
                            it.matchedLibraryId,
                        ).toEntity(entryId, now)
                    },
                )
            } else {
                // No food, invalid output, or every item dropped by validation → manual entry.
                food.save(current.entry.copy(aiStatus = AiStatus.FAILED), emptyList())
            }
        }

        /** Owner tapped Confirm: final items replace the proposal; all are remembered (FR-005). */
        suspend fun confirm(entryId: String, items: List<NewItem>, slot: MealSlot) {
            val e = food.get(entryId) ?: return
            food.save(
                e.entry.copy(aiStatus = AiStatus.CONFIRMED, mealSlot = slot),
                items.map {
                    it.toEntity(entryId, clock.nowMillis())
                },
            )
            items.forEach { library.learn(it) }
        }
    }

/** Fatal kinds that the owner can fix (003 G8) → a Today banner with a fix button. */
private val OWNER_FIXES = setOf(
    FatalReason.BAD_KEY,
    FatalReason.BAD_REQUEST,
    FatalReason.NOT_IN_FREE_TIER,
    FatalReason.MODEL_NOT_FOUND,
)
