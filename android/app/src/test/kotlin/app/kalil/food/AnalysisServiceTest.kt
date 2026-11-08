package app.kalil.food

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.FatalReason
import app.kalil.ai.FoodAnalysis
import app.kalil.ai.FoodRequest
import app.kalil.ai.GeminiProvider
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.model.AiStatus
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AnalysisServiceTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private var next: AiResult<FoodAnalysis> = AiResult.Retryable("offline")
    private val requests = mutableListOf<FoodRequest>()
    private val fakeAi = object : AiProvider {
        override suspend fun analyzeFood(
            request: FoodRequest,
        ): AiResult<FoodAnalysis> = next.also { requests += request }
    }
    private val service by lazy {
        AnalysisService(
            context,
            food,
            PhotoStore(context, t.dayClock),
            library,
            fakeAi,
            AiRateLimiter(),
            t.db.profileDao(),
            t.dayClock,
        )
    }

    @Before fun wm() = WorkManagerTestInitHelper.initializeTestWorkManager(
        context,
        Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
    )

    @After fun close() = t.close()

    @Test
    fun `F04_G2 text entry - pending, retry offline, proposal not counted, confirm counts and is learned`() = runTest {
        val id = service.startText("2 eggs and a slice of bread", MealSlot.BREAKFAST)
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(WorkManager.getInstance(context).getWorkInfosForUniqueWork("analyze-$id").get()).hasSize(1)

        assertThat(service.analyze(id)).isEqualTo(AnalyzeOutcome.Retry) // offline / quota
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)

        next = AiResult.Ok(GeminiProvider.parse(File("src/test/resources/fixtures/gemini/valid.json").readText()))
        assertThat(service.analyze(id)).isEqualTo(AnalyzeOutcome.Done)
        assertThat(requests.last().text).isEqualTo("2 eggs and a slice of bread")
        val proposed = food.get(id)!!
        assertThat(proposed.entry.aiStatus).isEqualTo(AiStatus.PROPOSED)
        assertThat(proposed.counts).isFalse() // not in totals before Confirm (Constitution II)

        service.confirm(
            id,
            listOf(NewItem("שקשוקה", 350.0, 385.0, 21.0, 16.0, 26.0, ItemOrigin.AI)),
            MealSlot.BREAKFAST,
        )
        val confirmed = food.get(id)!!
        assertThat(confirmed.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(confirmed.counts).isTrue()
        assertThat(confirmed.kcal).isEqualTo(385.0)
        assertThat(library.search("שקשוקה").first().single().servingGrams).isEqualTo(350.0)
        // Analysing again does nothing (idempotent).
        assertThat(service.analyze(id)).isEqualTo(AnalyzeOutcome.Done)
    }

    @Test
    fun `F05_B6 F05_B4 no key stops quietly, no food marks failed`() = runTest {
        val id = service.startText("??", null)
        next = AiResult.Fatal(FatalReason.NO_KEY)
        assertThat(service.analyze(id)).isEqualTo(AnalyzeOutcome.Stop)
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        next = AiResult.Ok(FoodAnalysis.NoFood)
        service.analyze(id)
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.FAILED)
    }

    @Test
    fun `duplicate enqueue for the same entry is one work item`() = runTest {
        val id = service.startText("toast", null)
        service.enqueue(id)
        service.enqueue(id)
        assertThat(WorkManager.getInstance(context).getWorkInfosForUniqueWork("analyze-$id").get()).hasSize(1)
    }

    private val proposal get() = AiResult.Ok(
        GeminiProvider.parse(File("src/test/resources/fixtures/gemini/valid.json").readText()),
    )

    @Test
    fun `F05_B1 result arriving after the owner entered it manually does not overwrite it (review P4 #1)`() = runTest {
        val id = service.startText("omelette", null)
        val manual = food.get(id)!!
        food.save(
            manual.entry.copy(aiStatus = AiStatus.CONFIRMED),
            listOf(NewItem("Omelette", null, 500.0, 30.0, 2.0, 40.0, ItemOrigin.MANUAL).toEntity(id, 0)),
        )
        next = proposal
        service.analyze(id) // Gemini answers late
        val after = food.get(id)!!
        assertThat(after.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(after.items.map { it.name }).containsExactly("Omelette")
    }

    @Test
    fun `entry deleted during analysis stays deleted`() = runTest {
        val id = service.startText("toast", null)
        food.softDelete(id)
        next = proposal
        service.analyze(id)
        assertThat(food.get(id)!!.entry.deletedAt).isNotNull()
    }

    @Test
    fun `F05_B5 all items dropped - FAILED (manual entry), never an empty proposal`() = runTest {
        val id = service.startText("salad", null)
        next = AiResult.Ok(FoodAnalysis.Proposal(emptyList(), emptyList(), hiddenFatLikely = false, notes = ""))
        service.analyze(id)
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.FAILED)
        assertThat(food.get(id)!!.entry.note).isEqualTo("salad") // owner's text kept
    }
}
