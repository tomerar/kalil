package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.edit.EditEntryViewModel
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
import java.io.File
import java.time.LocalDate

/**
 * T409 F23 / F24 below the screen (004 FR-L02, G15, G19–G21): the edit sheet's conflict choice, what a delete and
 * its Undo do to the fast, the stamps an Undo writes, planned copies and shared photos. Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class F23F24DataTest : FlowTest() {
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    private val rice = NewItem("Rice", 200.0, 260.0, 6.0, 56.0, 2.0, ItemOrigin.MANUAL)
    private val chicken = NewItem("Chicken", 150.0, 250.0, 46.0, 0.0, 6.0, ItemOrigin.MANUAL)

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private suspend fun sheet(id: String) = EditEntryViewModel(
        SavedStateHandle(mapOf("entryId" to id)),
        food,
        undo,
        t.dayClock,
    ).also { vm -> real { vm.state.first { it.form != null } } }

    /** Eating window 08:00–20:00: the fast runs 20:00 → 08:00 (G15). */
    private suspend fun fastingPlan() = t.db.fastingConfigDao().upsert(
        FastingConfigEntity(
            createdAt = 0,
            updatedAt = 0,
            mode = FastingMode.INTERMITTENT,
            windowStartMin = 8 * 60,
            windowEndMin = 20 * 60,
        ),
    )

    private suspend fun fastStatus() = t.db.fastLogDao().all().filter { it.deletedAt == null }
        .maxBy { it.startAt }.status

    @Test
    fun `F23_B1 G21 the meal changed while the sheet was open - nothing overwritten, Use theirs, then Keep mine`() =
        runTest {
            val id = food.log(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)
            val vm = sheet(id)
            vm.onAmount(0, "100") // his draft: half the rice
            // Meanwhile a Claude correction (another writer) changes the meal.
            val theirs = food.get(id)!!
            food.save(theirs.entry, theirs.items.map { it.copy(kcal = 300.0) })
            vm.save()
            real { vm.state.first { it.conflict } }
            assertThat(vm.state.value.entryDeleted).isFalse()
            assertThat(food.get(id)!!.items.single().kcal).isEqualTo(300.0) // nothing overwritten silently
            assertThat(vm.state.value.form!!.items.single().amount).isEqualTo("100") // his draft is still here

            vm.useLatest() // "Use theirs": the sheet shows the meal as it is now
            real { vm.state.first { !it.conflict } }
            assertThat(vm.state.value.form!!.items.single().values.kcal).isEqualTo("300")
            assertThat(food.get(id)!!.items.single().kcal).isEqualTo(300.0)

            vm.onAmount(0, "100")
            val again = food.get(id)!!
            food.save(again.entry.copy(note = "from Claude"), again.items) // and once more
            vm.save()
            real { vm.state.first { it.conflict } }
            vm.keepMine() // "Keep mine": his draft over the newer meal, one write
            real { vm.state.first { it.done } }
            assertThat(food.get(id)!!.items.single().kcal).isEqualTo(150.0)
            assertThat(undo.flow.replayCache.last()).isInstanceOf(UndoEvent.Edited::class.java)
        }

    @Test
    fun `F23_E1 G15 deleting the meal that broke the fast reopens it - Undo of the delete breaks it again`() = runTest {
        fastingPlan()
        hours(9) // 22:00, inside tonight's fast
        val id = food.log(LogRequest(FoodSource.MANUAL, listOf(rice))).entryId
        assertThat(fastStatus()).isEqualTo(FastStatus.BROKEN_EARLY)
        hours(0.1)
        assertThat(food.softDelete(id)).isTrue()
        assertThat(fastStatus()).isEqualTo(FastStatus.ACTIVE)
        hours(0.1)
        food.undo(UndoEvent.Deleted(id))
        assertThat(food.get(id)!!.entry.deletedAt).isNull()
        assertThat(fastStatus()).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    @Test
    fun `F23_R1 G20 Undo after delete brings the entry and all its items back, stamped now so they push again`() =
        runTest {
            val id = food.log(FoodSource.MANUAL, listOf(rice, chicken), slot = MealSlot.LUNCH)
            hours(0.5)
            food.softDelete(id)
            val tombstone = food.get(id)!!.entry.updatedAt
            hours(0.5)
            val now = t.clock.millis()
            food.undo(UndoEvent.Deleted(id))
            val back = food.get(id)!!
            assertThat(back.entry.deletedAt).isNull()
            assertThat(back.items.map { it.name }).containsExactly("Rice", "Chicken")
            assertThat(back.items.all { it.deletedAt == null }).isTrue()
            assertThat(back.entry.updatedAt).isAtLeast(now)
            assertThat(back.entry.updatedAt).isGreaterThan(tombstone)
            assertThat(back.items.map { it.updatedAt }.toSet()).containsExactly(back.entry.updatedAt)
            assertThat(food.observeDay("2026-11-07").first().map { it.entry.id }).containsExactly(id)
        }

    @Test
    fun `F24_G3 G19 a planned copy counts in its own day and breaks no fast until its time has passed`() = runTest {
        fastingPlan()
        hours(8.5) // Sat 21:30: a late snack (it breaks tonight's fast — that one is real)
        val snack = food.log(
            LogRequest(FoodSource.MANUAL, listOf(NewItem("Snack", 50.0, 200.0, 2.0, 30.0, 8.0, ItemOrigin.MANUAL))),
        ).entryId
        val copied = food.copy(listOf(snack), CopyPlan.Target(LocalDate.parse("2026-11-08")))!!
        val copy = food.get(copied.newIds.single())!!
        assertThat(copy.entry.logicalDay).isEqualTo("2026-11-08")
        assertThat(copy.entry.loggedAt).isGreaterThan(t.clock.millis()) // planned (G19)
        assertThat(food.observeDay("2026-11-08").first().map { it.entry.id }).containsExactly(copy.entry.id)
        assertThat(food.observeDay("2026-11-07").first().map { it.entry.id }).containsExactly(snack)

        hours(23) // Sun 20:30: Sunday night's fast has started; the planned 21:30 snack hasn't happened yet
        habits.syncFastLog()
        assertThat(fastStatus()).isEqualTo(FastStatus.ACTIVE)
        hours(1.25) // 21:45: its time has passed — now it is a meal in the fast
        habits.syncFastLog()
        assertThat(fastStatus()).isEqualTo(FastStatus.BROKEN_EARLY)
    }

    @Test
    fun `F24_M1 a copied photo meal - deleting the source keeps the photo for the copy`() = runTest {
        val photo = File(ctx.filesDir, "photos/2026/11/lunch.jpg").apply {
            parentFile!!.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val source = food.log(
            FoodSource.PHOTO,
            listOf(rice),
            slot = MealSlot.LUNCH,
            photoPath = "2026/11/lunch.jpg",
            aiStatus = AiStatus.CONFIRMED,
        )
        val copyId = food.copy(listOf(source), CopyPlan.Target(LocalDate.parse("2026-11-08")))!!.newIds.single()
        assertThat(food.get(copyId)!!.entry.photoPath).isEqualTo("2026/11/lunch.jpg")
        food.softDelete(source)
        assertThat(food.get(copyId)!!.entry.photoPath).isEqualTo("2026/11/lunch.jpg")
        assertThat(photo.exists()).isTrue() // a delete never removes a photo another live meal uses
        // Undo of the delete: the source has its photo again (only retention removes a photo file, SM-D-03).
        food.restore(source)
        assertThat(food.get(source)!!.entry.photoPath).isEqualTo("2026/11/lunch.jpg")
        assertThat(photo.exists()).isTrue()
    }

    @Test
    fun `F24_E1 copy to today at a time later than now is placed now`() = runTest {
        // Yesterday's dinner at 19:30; today it is 13:00, so 19:30 today is still ahead.
        val eatenAt = t.clock.millis() - (17.5 * 3_600_000).toLong()
        val source = food.get(food.log(FoodSource.MANUAL, listOf(rice), MealSlot.DINNER, eatenAt = eatenAt))!!
        assertThat(source.entry.logicalDay).isEqualTo("2026-11-06")
        val copyId = food.copy(listOf(source.entry.id), CopyPlan.Target(LocalDate.parse("2026-11-07")))!!
            .newIds.single()
        val copy = food.get(copyId)!!
        assertThat(copy.entry.logicalDay).isEqualTo("2026-11-07")
        assertThat(copy.entry.loggedAt).isEqualTo(t.clock.millis()) // now, never planned on today
        assertThat(copy.entry.copiedFromId).isEqualTo(source.entry.id)
        assertThat(copy.entry.mealSlot).isEqualTo(MealSlot.DINNER)
    }
}
