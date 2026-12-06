package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-03 (H1-3): an Undo whose group the journal refuses (FR-H41 „נערך אחרי זה“, a fingerprint clash) writes nothing —
 * it never falls back to the old per-event inverse, which overwrote the newer edit or revived a deleted Claude meal
 * next to its re-import. The old path is only for an event without a group, or a group the journal no longer has.
 */
@RunWith(AndroidJUnit4::class)
class F103UndoRefusedTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = ChangeWriter(t.db, t.dayClock, stamps))

    @After fun close() = t.close()

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun live() = t.db.foodEntryDao().all().filter { it.deletedAt == null }

    @Test
    fun `F1-03 Undo of a log edited since is refused - the newer values stay`() = runTest {
        val undo = (food.log(LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)) as LogOutcome.Logged)
            .undo
        val entry = food.get(undo.entryId)!!
        assertThat(
            food.saveIfUnchanged(entry.entry.id, entry.version()) { cur ->
                cur.entry.copy(mealSlot = MealSlot.DINNER) to cur.items.map { it.copy(kcal = 300.0) }
            },
        ).isTrue()

        assertThat(food.undo(undo)).isFalse()
        val now = food.get(undo.entryId)!!
        assertThat(now.entry.deletedAt).isNull()
        assertThat(now.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(now.items.single().kcal).isEqualTo(300.0)
    }

    @Test
    fun `F1-03 Undo of a Claude meal's delete after it was imported again is refused - one live copy`() = runTest {
        fun claude() = LogRequest(FoodSource.CLAUDE, listOf(rice), slot = MealSlot.LUNCH, fingerprint = "fp-f103")
        val a = (food.log(claude()) as LogOutcome.Logged).undo
        val deleted = food.deleteWithUndo(a.entryId)!!
        val b = (food.log(claude()) as LogOutcome.Logged).undo // shared again after the delete

        assertThat(food.undo(deleted)).isFalse()
        assertThat(live().map { it.id }).containsExactly(b.entryId)
    }
}
