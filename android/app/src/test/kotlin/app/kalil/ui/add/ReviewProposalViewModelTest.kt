package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.core.food.HiddenFat
import app.kalil.core.food.NutritionItem
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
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
    fun `RX3 the review's total reads as the tray rounds it - 306,6 kcal is 307, not 306`() {
        val pasta = ReviewItem(NutritionItem("Pasta", null, 306.6, 10.0, 60.0, 2.0, null), false, null)
        assertThat(ReviewUiState(items = listOf(pasta)).totalKcal).isEqualTo(307)
    }

    @Test
    fun `F05_G1 F28_B7 edit grams (scales), add an item, hidden fat, a double tap confirms once`() = runTest {
        val id = food.log(
            FoodSource.PHOTO,
            listOf(NewItem("Rice", 150.0, 195.0, 4.0, 42.0, 0.5, ItemOrigin.AI, 0.4)),
            aiStatus = AiStatus.PROPOSED,
        )
        val vm =
            ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to id)), food, UndoEvents())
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

    @Test
    fun `F42_U1 008 PENDING and FAILED both open the needs-details review, delete soft-deletes with Undo`() = runTest {
        val pending = food.log(FoodSource.PHOTO, emptyList(), photoPath = "photos/p.jpg", aiStatus = AiStatus.PENDING)
        val failed = food.log(FoodSource.PHOTO, emptyList(), photoPath = "photos/f.jpg", aiStatus = AiStatus.FAILED)
        val undo = UndoEvents()
        for (id in listOf(pending, failed)) {
            val vm = ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to id)), food, undo)
            withContext(Dispatchers.Default) {
                withTimeout(10_000) { vm.state.first { it.phase == ReviewPhase.NEEDS_DETAILS } }
            }
        }
        val vm = ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to pending)), food, undo)
        withContext(Dispatchers.Default) {
            withTimeout(10_000) { vm.state.first { it.phase == ReviewPhase.NEEDS_DETAILS } }
        }
        vm.delete()
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.done } } }
        assertThat(food.get(pending)!!.entry.deletedAt).isNotNull()
        assertThat(food.get(pending)!!.entry.photoPath).isEqualTo("photos/p.jpg") // the file reference stays (D-40)
        assertThat(undo.flow.replayCache.single()).isInstanceOf(app.kalil.food.UndoEvent.DeletedMany::class.java)
    }
}
