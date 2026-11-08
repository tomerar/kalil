package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.ai.AiProvider
import app.kalil.ai.AiResult
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.NutritionItem
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.AnalysisService
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvents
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
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewProposalViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val noAi = object : AiProvider {
        override suspend fun analyzeFood(request: app.kalil.ai.FoodRequest) = AiResult.Retryable("unused")
    }
    private val analysis by lazy {
        AnalysisService(
            context,
            food,
            PhotoStore(context, t.dayClock),
            library,
            noAi,
            AiRateLimiter(),
            t.db.profileDao(),
            t.dayClock,
        )
    }

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    @Test
    fun `F05_G1 edit grams (scales), add an item, hidden fat, confirm once`() = runTest {
        val id = food.log(
            FoodSource.PHOTO,
            listOf(NewItem("Rice", 150.0, 195.0, 4.0, 42.0, 0.5, ItemOrigin.AI, 0.4)),
            aiStatus = AiStatus.PROPOSED,
        )
        val vm = ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to id)), food, analysis, UndoEvents())
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.items.isNotEmpty() } } }

        vm.update(0, vm.state.value.items[0].item.copy(grams = 250.0)) // grams only → scaled
        assertThat(vm.state.value.items[0].item.kcal).isWithin(1e-9).of(325.0)
        vm.add(NutritionItem("Salad", null, 80.0, 2.0, 6.0, 5.0, null))
        vm.hiddenFat(HiddenFat.TABLESPOON)
        assertThat(vm.state.value.totalKcal).isEqualTo(525)

        vm.confirm("Oil (estimate)")
        vm.confirm("Oil (estimate)") // double tap
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.done } } }
        val saved = food.get(id)!!
        assertThat(saved.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(saved.items.map { it.name }).containsExactly("Rice", "Salad", "Oil (estimate)")
        assertThat(t.db.libraryFoodDao().all().first { it.name == "Rice" }.useCount).isEqualTo(1)
    }
}
