package app.kalil.qa

import android.Manifest
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.food.HiddenFat
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.onboarding.OnboardingPath
import app.kalil.core.onboarding.OnboardingProgress
import app.kalil.core.onboarding.OnboardingStep
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvents
import app.kalil.food.barcode.BarcodeScanner
import app.kalil.food.barcode.OpenFoodFacts
import app.kalil.habits.FastingAlarms
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.ReminderRepository
import app.kalil.ui.add.BarcodePhase
import app.kalil.ui.add.BarcodeViewModel
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.add.ReviewProposalViewModel
import app.kalil.ui.onboarding.onboardingStart
import app.kalil.ui.onboarding.resumeStack
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * T448b — F28 food/UI cases (004 Phase 20.5): double taps, process death mid-confirm, onboarding at every step, a
 * meal logged while the fasting alarm fires. The other F28 food cases carry their IDs where they already lived
 * (FoodWritePathTest, ClaudeMealViewModelTest, ReviewProposalViewModelTest, FoodUndoTest, TodaySelectedDayTest,
 * F17LifeModesTest, F01OnboardingResumeTest). Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class F28FoodRobustnessTest : FlowTest() {
    private val library by lazy { LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock) }
    private val undo = UndoEvents()

    @Before fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun resetMain() = Dispatchers.resetMain()

    /** Room and DataStore answer on their own threads: wait in real time. */
    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { block() } }

    private suspend fun until(check: suspend () -> Boolean) = real {
        while (!check()) delay(POLL_MS)
    }

    // ---- B7: a double tap saves once ---------------------------------------------------------------------------

    private fun barcode(handle: SavedStateHandle = SavedStateHandle()) = BarcodeViewModel(
        handle,
        PhotoStore(ctx, t.dayClock),
        BarcodeScanner(ctx),
        OpenFoodFacts(OkHttpClient(), "http://127.0.0.1:9/"),
        library,
        t.db.profileDao(),
        undo,
    ).apply {
        edit {
            copy(
                phase = BarcodePhase.NOT_FOUND,
                barcode = "7290011194246",
                name = "Hummus",
                kcal100 = "250",
                protein100 = "7",
                carbs100 = "12",
                fat100 = "19",
                grams = "50",
            )
        }
    }

    private suspend fun barcodeEntries() = t.db.foodEntryDao().all().filter { it.source == FoodSource.BARCODE }

    @Test
    fun `F28_B7 Barcode - a double tap on Log saves one entry and counts the product once`() = runTest {
        val vm = barcode()
        vm.log()
        vm.log() // the second tap while the first is still writing
        real { vm.state.first { it.done } }
        real { delay(SETTLE_MS) }
        assertThat(barcodeEntries()).hasSize(1)
        assertThat(library.byBarcode("7290011194246")!!.useCount).isEqualTo(1)
    }

    // ---- I1: process death mid-confirm: no duplicate, no half-saved meal ---------------------------------------

    @Test
    fun `F28_I1 Barcode - killed after the log was written - the reopened screen logs it once`() = runTest {
        val handle = SavedStateHandle()
        val first = barcode(handle)
        first.log()
        until { barcodeEntries().isNotEmpty() } // written; the screen never saw "done" (the process died)
        val again = barcode(handle) // the system restores the screen from its saved state
        again.log()
        real { again.state.first { it.done } }
        assertThat(barcodeEntries()).hasSize(1)
        assertThat(library.byBarcode("7290011194246")!!.useCount).isEqualTo(1)
        assertThat(t.db.foodItemDao().forEntry(barcodeEntries().single().id)).hasSize(1)
    }

    private fun manual(handle: SavedStateHandle) = ManualEntryViewModel(handle, food, library, undo)

    private suspend fun owned() =
        t.db.libraryFoodDao().all().filter {
            it.deletedAt == null && it.origin == app.kalil.core.model.FoodOrigin.OWNER
        }

    @Test
    fun `F28_I1 Manual - killed after Save wrote the meal - the reopened form saves it once, the My food once`() =
        runTest {
            val handle = SavedStateHandle()
            manual(handle).apply {
                onItem(0, ItemForm(name = "Rice", grams = "200", kcal = "260"))
                onSaveToMyFoods(true)
                save()
            }
            until { owned().isNotEmpty() } // meal and My food written (one transaction, A-8), no "done" seen
            val again = manual(handle) // the form comes back from the saved state
            assertThat(again.state.value.items.single().name).isEqualTo("Rice")
            again.save()
            real { again.state.first { it.done } }
            val manual = t.db.foodEntryDao().all().filter { it.source == FoodSource.MANUAL }
            assertThat(manual).hasSize(1)
            assertThat(t.db.foodItemDao().forEntry(manual.single().id)).hasSize(1)
            val saved = owned().single()
            assertThat(saved.name).isEqualTo("Rice")
            assertThat(saved.useCount).isEqualTo(1)
            assertThat(saved.favorite).isFalse() // FR-M13: saving never stars
        }

    @Test
    fun `F28_I1 Review - killed after Confirm wrote - the reopened review is done, nothing learned twice`() =
        runTest {
            val id = food.log(
                FoodSource.PHOTO,
                listOf(NewItem("Rice", 150.0, 195.0, 4.0, 42.0, 0.5, ItemOrigin.AI, 0.4)),
                aiStatus = AiStatus.PROPOSED,
            )
            val handle = SavedStateHandle(mapOf("entryId" to id))
            val first = ReviewProposalViewModel(handle, food, undo)
            real { first.state.first { it.items.isNotEmpty() } }
            first.hiddenFat(HiddenFat.TABLESPOON)
            first.confirm("Oil (estimate)")
            until { food.get(id)!!.entry.aiStatus == AiStatus.CONFIRMED }
            val items = food.get(id)!!.items.map { it.id }

            val again = ReviewProposalViewModel(handle, food, undo) // the back stack brings the review back
            real { again.state.first { it.items.isNotEmpty() || it.done } }
            again.confirm("Oil (estimate)") // he taps Confirm again: the meal is already confirmed
            real { again.state.first { it.done } }
            real { delay(SETTLE_MS) }
            assertThat(t.db.foodEntryDao().all()).hasSize(1)
            assertThat(food.get(id)!!.items.map { it.id }).containsExactlyElementsIn(items)
            assertThat(t.db.libraryFoodDao().all().first { it.name == "Rice" }.useCount).isEqualTo(1)
            assertThat(t.db.libraryFoodDao().all().first { it.name == "Oil (estimate)" }.useCount).isEqualTo(1)
        }

    // ---- I2: onboarding killed at every step ------------------------------------------------------------------

    @Test
    fun `F28_I2 onboarding killed at every step resumes at that step - done or not, Back walks the path`() {
        OnboardingPath.entries.forEach { path ->
            path.steps.forEach { step ->
                val saved = OnboardingProgress.decode(OnboardingProgress(path, step).encode())!!
                // Swiped away at [step]: the next start opens it — also when a restore already marked "done".
                assertThat(onboardingStart(done = false, saved = saved, folderAccessOk = true)?.step).isEqualTo(step)
                assertThat(onboardingStart(done = true, saved = saved, folderAccessOk = true)?.step).isEqualTo(step)
                val stack = resumeStack(saved)
                assertThat(stack).isEqualTo(path.steps.drop(1).filter { it.ordinal <= step.ordinal })
                if (step != OnboardingStep.WELCOME) assertThat(stack.last()).isEqualTo(step)
            }
        }
        // Only leaving the last step clears it: then (and only then) the start is Today.
        assertThat(onboardingStart(done = true, saved = null, folderAccessOk = true)).isNull()
        assertThat(onboardingStart(done = false, saved = null, folderAccessOk = true)?.step)
            .isEqualTo(OnboardingStep.WELCOME)
    }

    // ---- M2: a meal logged while the fasting alarm fires (B5) --------------------------------------------------

    @Test
    fun `F28_M2 a meal logged while the fasting alarm fires - no deadlock, one ACTIVE fast at most`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 6 * 60, windowEndMin = 13 * 60))
        val coordinator = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        val alarms = FastingAlarms(ctx, habits, ReminderRepository(t.db, t.dayClock), t.dayClock, coordinator)
            .apply { createChannel() }
        val observers = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        coordinator.start(observers) // every commit re-arms after it (the app's invalidation observer)
        try {
            real {
                repeat(ROUNDS) { round ->
                    listOf(
                        async(Dispatchers.Default) { meal(round) },
                        async(Dispatchers.Default) { coordinator.fireNow(AlarmChannel.FAST_WINDOW_CLOSES_SOON) },
                        async(Dispatchers.Default) { alarms.refresh() },
                        async(Dispatchers.Default) { coordinator.onAlarm(AlarmChannel.FAST_ONGOING.name) },
                        async(Dispatchers.Default) { habits.syncFastLog() },
                    ).awaitAll()
                    assertThat(activeFasts()).isAtMost(1)
                }
            }
        } finally {
            observers.cancel()
        }
        val meals = t.db.foodEntryDao().all().filter { it.deletedAt == null && it.note?.startsWith("F28") == true }
        assertThat(meals).hasSize(ROUNDS)
        meals.forEach { assertThat(t.db.foodItemDao().forEntry(it.id)).hasSize(1) } // never half a meal
    }

    private suspend fun activeFasts() =
        t.db.fastLogDao().all().count { it.deletedAt == null && it.status == FastStatus.ACTIVE }

    private suspend fun meal(round: Int) = food.log(
        FoodSource.MANUAL,
        listOf(NewItem("Snack $round", 50.0, 120.0, 2.0, 15.0, 5.0, ItemOrigin.MANUAL)),
        note = "F28 $round",
    )

    private companion object {
        const val WAIT_MS = 20_000L
        const val POLL_MS = 10L
        const val SETTLE_MS = 300L
        const val ROUNDS = 12
    }
}
