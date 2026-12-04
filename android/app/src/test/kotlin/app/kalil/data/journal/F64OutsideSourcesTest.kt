package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.data.TestDb
import app.kalil.data.entity.ChangeJournalEntity
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 QA F64 (FR-H47, A-5, A-10, ux §10): a write from outside the app (a notification action) is journaled with its
 * source; a repeated notification tap is one group; each change undoes on its own, from the app too.
 */
@RunWith(AndroidJUnit4::class)
class F64OutsideSourcesTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    @After fun close() = t.close()

    private suspend fun groups(): Map<String, List<ChangeJournalEntity>> =
        t.db.changeJournalDao().all().groupBy { it.groupId }

    private suspend fun liveWater() = t.db.waterEntryDao().all().filter { it.deletedAt == null }

    private fun cup(id: String) = DrinkRequest(DrinkCatalog.WATER, 250, "Water", id = id)

    @Test
    fun `F64_B1 the same notification action tapped twice logs one drink in one group`() = runTest {
        // The notification's firing id is the row id (B7/NEW-13): a second tap finds it and writes nothing.
        withContext(ChangeSource(Source.NOTIFICATION)) {
            food.logDrink(cup("firing-1"))
            food.logDrink(cup("firing-1"))
        }
        assertThat(liveWater().map { it.id }).containsExactly("firing-1")
        val g = groups().values.single()
        assertThat(g.first().source).isEqualTo(Source.NOTIFICATION)
        assertThat(g.first().area).isEqualTo(Area.WATER)
        assertThat(g.first().kind).isEqualTo(Kind.ADD)
    }

    @Test
    fun `F64_M1 F64_R1 a drink from a notification and one in the app - each undoes on its own, from the app`() =
        runTest {
            withContext(ChangeSource(Source.NOTIFICATION)) { food.logDrink(cup("from-notification")) }
            food.logDrink(cup("in-app"))
            val bySource = groups().values.associate { it.first().source to it.first().groupId }
            assertThat(bySource.keys).containsExactly(Source.NOTIFICATION, Source.APP)
            // From the app („שינויים“ › „הסר“): the notification's drink goes, the in-app one stays.
            assertThat(food.revertGroup(bySource.getValue(Source.NOTIFICATION)))
                .isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(liveWater().map { it.id }).containsExactly("in-app")
            // …and the in-app one undoes separately.
            assertThat(food.revertGroup(bySource.getValue(Source.APP))).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(liveWater()).isEmpty()
            assertThat(groups().values.map { it.first().kind })
                .containsExactly(Kind.ADD, Kind.ADD, Kind.REVERT, Kind.REVERT)
        }
}
