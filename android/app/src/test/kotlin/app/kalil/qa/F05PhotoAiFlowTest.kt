package app.kalil.qa

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.BackoffPolicy
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.WorkManagerImpl
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.ai.FatalReason
import app.kalil.ai.FoodAnalysis
import app.kalil.ai.FoodRequest
import app.kalil.ai.GeminiProvider
import app.kalil.backup.BackupSeed
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.PortionMath
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.AiStatus
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.food.AnalysisService
import app.kalil.food.AnalyzeOutcome
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.add.ReviewPhase
import app.kalil.ui.add.ReviewProposalScreen
import app.kalil.ui.add.ReviewProposalViewModel
import app.kalil.ui.add.ReviewUiState
import app.kalil.ui.theme.KalilTheme
import app.kalil.work.AnalyzeWorker
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * QA F05 (photo → Gemini → review → confirm), qa-flows.md. Clock: 2026-11-07 13:00 Bangkok.
 * Parsing/validation cases also live in GeminiParsingTest, GeminiProviderTest, NutritionValidatorTest,
 * AiRateLimiterTest, AnalysisServiceTest and ReviewProposalViewModelTest (names carry the case IDs).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class F05PhotoAiFlowTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val library by lazy { LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock) }
    private val photos by lazy { PhotoStore(ctx, t.dayClock) }
    private val undo = UndoEvents()
    private var provider: AiProvider = ai
    private val service by lazy { newService() }

    /** A fresh service = the app after a restart (new rate limiter, same database and photos). */
    private fun newService() = AnalysisService(
        ctx,
        food,
        photos,
        library,
        object : AiProvider {
            override suspend fun analyzeFood(request: FoodRequest) = provider.analyzeFood(request)
        },
        AiRateLimiter(),
        t.db.profileDao(),
        t.dayClock,
    )

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        WorkManagerTestInitHelper.initializeTestWorkManager(
            ctx,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    @After fun resetMain() = Dispatchers.resetMain()

    /** What the camera hands over: a full-size JPEG in the capture cache. */
    private fun camera(): File {
        val bitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.rgb(200, 120, 40))
        return File(ctx.cacheDir, "capture-${System.nanoTime()}.jpg").apply {
            outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        }
    }

    private fun gemini(name: String): AiResult<FoodAnalysis> =
        AiResult.Ok(GeminiProvider.parse(File("src/test/resources/fixtures/gemini/$name").readText()))

    private fun works(id: String): List<WorkInfo> =
        WorkManager.getInstance(ctx).getWorkInfosForUniqueWork("analyze-$id").get()

    private suspend fun <T> await(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private fun review(id: String) =
        ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to id)), food, service, undo)

    private suspend fun ReviewProposalViewModel.awaitPhase(phase: ReviewPhase) = await {
        state.first { it.phase == phase }
    }

    private suspend fun enterManually(id: String, name: String, kcal: String) {
        val vm = ManualEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, library, undo, t.dayClock)
        await { vm.state.first { it.editing } }
        vm.onItem(0, ItemForm(name = name, kcal = kcal))
        vm.save()
        await { vm.state.first { it.done } }
    }

    private suspend fun countedKcal() = food.observeDay(t.dayClock.today()).first().filter {
        it.counts
    }.sumOf { it.kcal }

    private fun worker(analysis: AnalysisService, id: String) =
        TestListenableWorkerBuilder<AnalyzeWorker>(ctx)
            .setInputData(workDataOf(AnalyzeWorker.ENTRY_ID to id))
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(c: Context, name: String, params: WorkerParameters): ListenableWorker =
                        AnalyzeWorker(c, params, analysis)
                },
            )
            .build()

    private fun showReview(state: ReviewUiState) = compose.setContent {
        KalilTheme { ReviewProposalScreen(state, {}, { _, _ -> }, {}, {}, {}, {}, {}) }
    }

    @Test
    fun `F05_G1 photo - items proposed, oil 1 tbsp, confirm - counted and the library learns`() = runTest {
        val id = service.startPhoto(camera(), null)
        val pending = food.get(id)!!
        assertThat(pending.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(photos.file(pending.entry.photoPath!!).length()).isAtMost(PhotoStore.MAX_BYTES.toLong())

        ai.foodScript += gemini("valid.json")
        assertThat(service.analyze(id)).isEqualTo(AnalyzeOutcome.Done)
        assertThat(ai.foodRequests.single().photoJpeg).isNotNull()
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PROPOSED)
        assertThat(countedKcal()).isEqualTo(0.0) // a proposal is not eaten food yet

        val vm = review(id)
        vm.awaitPhase(ReviewPhase.PROPOSED)
        assertThat(vm.state.value.items.map { it.item.name }).containsExactly("שקשוקה", "לחם")
        vm.hiddenFat(HiddenFat.TABLESPOON)
        vm.confirm("Oil (estimate)")
        await { vm.state.first { it.done } }

        val oil = PortionMath.hiddenFat(HiddenFat.TABLESPOON)!!
        val saved = food.get(id)!!
        assertThat(saved.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(saved.items.map { it.name }).containsExactly("שקשוקה", "לחם", "Oil (estimate)")
        assertThat(countedKcal()).isEqualTo(330.0 + 160.0 + oil.kcal)
        val learned = t.db.libraryFoodDao().all().associateBy { it.name }
        assertThat(learned["שקשוקה"]!!.kcalPerServing).isEqualTo(330.0)
        assertThat(learned["Oil (estimate)"]!!.servingGrams).isEqualTo(oil.grams)
        assertThat(library.hints().map { it.name }).contains("שקשוקה") // sent to Gemini next time
    }

    @Test
    fun `F05_B1 offline - PENDING, waits for a network, manual kcal possible, analysed once online`() = runTest {
        val auto = service.startPhoto(camera(), null)
        val manual = service.startPhoto(camera(), null)
        val work = works(auto).single()
        assertThat(work.constraints.requiredNetworkType).isEqualTo(NetworkType.CONNECTED)

        ai.foodScript += FakeAiProvider.offline
        assertThat(service.analyze(auto)).isEqualTo(AnalyzeOutcome.Retry)
        assertThat(food.get(auto)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(food.get(auto)!!.entry.photoPath).isNotNull()

        enterManually(manual, "Omelette", "310") // no need to wait for the network
        assertThat(food.get(manual)!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(countedKcal()).isEqualTo(310.0)

        ai.foodScript += gemini("valid.json") // back online: the queued work runs again
        assertThat(service.analyze(auto)).isEqualTo(AnalyzeOutcome.Done)
        assertThat(food.get(auto)!!.entry.aiStatus).isEqualTo(AiStatus.PROPOSED)
        assertThat(service.analyze(manual)).isEqualTo(AnalyzeOutcome.Done) // already entered → no call
        assertThat(ai.foodRequests).hasSize(2)
        assertThat(food.get(manual)!!.items.map { it.name }).containsExactly("Omelette")
    }

    @Test
    fun `F05_B2 HTTP 429 keeps the entry PENDING with backoff, one call, the owner is told`() = runTest {
        val id = service.startPhoto(camera(), null)
        service.enqueue(id) // a second tap / reopen does not add a second job
        val work = works(id).single()
        val spec = WorkManagerImpl.getInstance(ctx).workDatabase.workSpecDao().getWorkSpec(work.id.toString())!!
        assertThat(spec.backoffPolicy).isEqualTo(BackoffPolicy.EXPONENTIAL)
        assertThat(spec.backoffDelayDuration).isEqualTo(60_000L)

        ai.foodScript += FakeAiProvider.quota429
        assertThat(worker(service, id).doWork()).isEqualTo(ListenableWorker.Result.retry())
        assertThat(ai.foodRequests).hasSize(1)
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(food.get(id)!!.counts).isFalse()

        val vm = review(id)
        vm.awaitPhase(ReviewPhase.WAITING)
        showReview(vm.state.value)
        compose.onNodeWithText("We'll recognise the food once there's a connection", substring = true).assertExists()
        compose.onNodeWithText("Enter manually").assertExists()
    }

    @Test
    fun `F05_B3 F05_B4 malformed answer or not food - FAILED, nothing counted, kind message, manual path`() = runTest {
        val broken = service.startPhoto(camera(), null)
        val notFood = service.startPhoto(camera(), null)
        ai.foodScript += FakeAiProvider.malformed
        ai.foodScript += FakeAiProvider.notFood
        assertThat(service.analyze(broken)).isEqualTo(AnalyzeOutcome.Done)
        assertThat(service.analyze(notFood)).isEqualTo(AnalyzeOutcome.Done)
        for (id in listOf(broken, notFood)) {
            val e = food.get(id)!!
            assertThat(e.entry.aiStatus).isEqualTo(AiStatus.FAILED)
            assertThat(e.items).isEmpty() // nothing guessed
            assertThat(e.entry.photoPath).isNotNull()
        }
        assertThat(countedKcal()).isEqualTo(0.0)

        val vm = review(notFood)
        vm.awaitPhase(ReviewPhase.FAILED)
        showReview(vm.state.value)
        compose.onNodeWithText("Couldn't identify food here", substring = true).assertExists()
        compose.onNodeWithText("Enter manually").assertExists()

        enterManually(broken, "Pad thai", "650")
        assertThat(food.get(broken)!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(countedKcal()).isEqualTo(650.0)
    }

    @Test
    fun `F05_B5 a 9000 kcal item is dropped before review, nothing absurd is stored or counted`() = runTest {
        val id = service.startPhoto(camera(), null)
        ai.foodScript += gemini("absurd.json")
        service.analyze(id)
        val proposed = food.get(id)!!
        assertThat(proposed.entry.aiStatus).isEqualTo(AiStatus.PROPOSED)
        assertThat(proposed.items.map { it.name }).containsExactly("Dressing")
        assertThat(t.db.foodItemDao().all().none { it.kcal >= 9000.0 }).isTrue()

        val vm = review(id)
        vm.awaitPhase(ReviewPhase.PROPOSED)
        assertThat(vm.state.value.items.map { it.item.name }).containsExactly("Dressing")
        assertThat(countedKcal()).isEqualTo(0.0)
    }

    @Test
    fun `F05_B6 no API key or AI off - the photo is still logged and waits for manual entry`() = runTest {
        val noKey = service.startPhoto(camera(), null) // empty script = no key
        val aiOff = service.startPhoto(camera(), null)
        assertThat(worker(service, noKey).doWork()).isEqualTo(ListenableWorker.Result.success()) // no retry loop
        ai.foodScript += AiResult.Fatal(FatalReason.AI_OFF)
        assertThat(service.analyze(aiOff)).isEqualTo(AnalyzeOutcome.Stop)
        for (id in listOf(noKey, aiOff)) {
            val e = food.get(id)!!
            assertThat(e.entry.aiStatus).isEqualTo(AiStatus.PENDING)
            assertThat(photos.file(e.entry.photoPath!!).exists()).isTrue()
        }
        enterManually(noKey, "Rice and chicken", "520")
        assertThat(food.get(noKey)!!.entry.photoPath).isNotNull() // the photo stays with the entry
        assertThat(countedKcal()).isEqualTo(520.0)
    }

    @Test
    fun `F05_M1 photo meal inside a fast - asked first, yes ends the fast once, as broken early`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        // 13:00 is inside the fast (eating window 14:00–22:00).
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog()
        assertThat(habits.shouldAskToBreakFast(eatenKcal = 0, floorKcal = 1500)).isTrue() // "Break the fast?"

        val id = service.startPhoto(camera(), null) // "Yes" → the camera
        val fast = t.db.fastLogDao().all().single()
        assertThat(fast.status).isEqualTo(FastStatus.BROKEN_EARLY)
        assertThat(fast.actualEndAt).isEqualTo(food.get(id)!!.entry.loggedAt)

        ai.foodScript += gemini("valid.json")
        service.analyze(id)
        val vm = review(id)
        vm.awaitPhase(ReviewPhase.PROPOSED)
        vm.confirm("Oil (estimate)")
        await { vm.state.first { it.done } }
        hours(1)
        habits.syncFastLog()
        hours(1) // 15:00, window open
        habits.syncFastLog()
        val fasts = t.db.fastLogDao().all().filter { it.deletedAt == null }
        assertThat(fasts.map { it.status }).containsExactly(FastStatus.BROKEN_EARLY)
        assertThat(fasts.single().actualEndAt).isEqualTo(fast.actualEndAt) // not moved by the confirm
    }

    @Test
    fun `F05_M2 photo meal outside the meal windows - check-in asked after Confirm, once`() = runTest {
        BackupSeed.seed(t.db)
        hours(4) // 17:00, outside every window
        val id = service.startPhoto(camera(), null)
        assertThat(food.get(id)!!.entry.offSchedule).isTrue()
        ai.foodScript += gemini("valid.json")
        service.analyze(id)

        val vm = review(id)
        vm.awaitPhase(ReviewPhase.PROPOSED)
        vm.confirm("Oil (estimate)")
        await { vm.state.first { it.done } }
        assertThat(undo.flow.first()).isEqualTo(UndoEvent.Logged(id)) // Today reacts to this with the check-in
        assertThat(food.get(id)!!.entry.offSchedule).isTrue()
        assertThat(habits.needsCheckIn(id)).isTrue()
        habits.checkIn(id, CheckInReason.HUNGRY)
        assertThat(habits.needsCheckIn(id)).isFalse()
    }

    @Test
    fun `F05_E1 fifth photo within a minute waits without a call, the 61st call of the day is blocked`() = runTest {
        repeat(DAILY_LIMIT + 1) { ai.foodScript += gemini("valid.json") }
        val first = List(5) { service.startPhoto(camera(), null) }
        val outcomes = first.map { service.analyze(it) }
        assertThat(
            outcomes.take(4),
        ).containsExactly(AnalyzeOutcome.Done, AnalyzeOutcome.Done, AnalyzeOutcome.Done, AnalyzeOutcome.Done)
        assertThat(outcomes[4]).isEqualTo(AnalyzeOutcome.Retry)
        assertThat(ai.foodRequests).hasSize(4)
        assertThat(food.get(first[4])!!.entry.aiStatus).isEqualTo(AiStatus.PENDING) // queued, not lost
        t.advance(61_000L)
        assertThat(service.analyze(first[4])).isEqualTo(AnalyzeOutcome.Done)

        // 55 more over the day, 16 s apart (within the per-minute limit) → 60 calls today.
        repeat(DAILY_LIMIT - 5) {
            t.advance(16_000L)
            assertThat(service.analyze(service.startText("toast $it", null))).isEqualTo(AnalyzeOutcome.Done)
        }
        assertThat(ai.foodRequests).hasSize(DAILY_LIMIT)
        hours(1)
        val blocked = service.startText("one more", null)
        assertThat(service.analyze(blocked)).isEqualTo(AnalyzeOutcome.Retry)
        assertThat(ai.foodRequests).hasSize(DAILY_LIMIT) // no call was made
        assertThat(food.get(blocked)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)

        hours(15) // next logical day (after 04:00) → allowed again
        assertThat(service.analyze(blocked)).isEqualTo(AnalyzeOutcome.Done)
    }

    @Test
    fun `F05_I1 F16_I1 app killed while analyzing - PENDING after reopen, re-queued, PROPOSED is kept`() = runTest {
        val id = service.startPhoto(camera(), null)
        provider = object : AiProvider {
            override suspend fun analyzeFood(request: FoodRequest): AiResult<FoodAnalysis> =
                error("process killed mid-request")
        }
        assertThat(worker(service, id).doWork()).isEqualTo(ListenableWorker.Result.retry())
        assertThat(food.get(id)!!.entry.aiStatus).isEqualTo(AiStatus.PENDING)

        // Reopen: a new service; the owner adds the key / the app re-queues everything pending.
        WorkManager.getInstance(ctx).cancelAllWork().result.get()
        WorkManager.getInstance(ctx).pruneWork().result.get()
        provider = ai
        val reopened = newService()
        reopened.retryPending()
        assertThat(works(id).map { it.state }).containsExactly(WorkInfo.State.ENQUEUED)
        ai.foodScript += gemini("valid.json")
        assertThat(reopened.analyze(id)).isEqualTo(AnalyzeOutcome.Done)

        // Killed again while the proposal waits for review: reopening shows the same proposal.
        val again = ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to id)), food, newService(), undo)
        again.awaitPhase(ReviewPhase.PROPOSED)
        assertThat(again.state.value.items.map { it.item.name }).containsExactly("שקשוקה", "לחם")
        assertThat(food.pending()).isEmpty()
    }

    @Test
    fun `F05_R1 after the quota resets the queue is processed once per photo`() = runTest {
        val a = service.startPhoto(camera(), null)
        val b = service.startPhoto(camera(), null)
        ai.foodScript += FakeAiProvider.quota429
        ai.foodScript += FakeAiProvider.quota429
        assertThat(listOf(a, b).map { service.analyze(it) }).containsExactly(AnalyzeOutcome.Retry, AnalyzeOutcome.Retry)
        assertThat(food.pending().map { it.entry.id }).containsExactly(a, b)

        t.advance(61_000L) // quota reset
        repeat(2) { ai.foodScript += gemini("valid.json") }
        service.retryPending()
        service.retryPending() // e.g. key saved twice
        assertThat(works(a)).hasSize(1)
        assertThat(works(b)).hasSize(1)
        // The worker may run twice for the same photo (re-delivery): only the first one calls Gemini.
        repeat(2) { listOf(a, b).forEach { assertThat(service.analyze(it)).isEqualTo(AnalyzeOutcome.Done) } }
        assertThat(ai.foodRequests).hasSize(4) // 2 refused by quota + 1 per photo
        for (id in listOf(a, b)) {
            val e = food.get(id)!!
            assertThat(e.entry.aiStatus).isEqualTo(AiStatus.PROPOSED)
            assertThat(e.items).hasSize(2) // not doubled
        }
        assertThat(t.db.foodEntryDao().all()).hasSize(2)
        assertThat(food.pending()).isEmpty()
    }

    private companion object {
        const val DAILY_LIMIT = 60
    }

    @Test
    fun `F05_B5 a macro-mismatched AI item is highlighted on review (BUG-004)`() = runTest {
        val id = service.startPhoto(camera(), null)
        ai.foodScript += gemini("absurd.json") // "Dressing": 300 kcal, macros = 22 kcal, confidence 0.8
        service.analyze(id)
        val vm = review(id)
        vm.awaitPhase(ReviewPhase.PROPOSED)
        assertThat(vm.state.value.items.single().lowConfidence).isTrue()
    }
}
