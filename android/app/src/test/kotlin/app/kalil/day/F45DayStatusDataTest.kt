package app.kalil.day

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupService
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
import app.kalil.sync.DataRepoExporter
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** 008 T541c: the one day_status writer, the skip clear inside the food write, History's query and the export. */
@RunWith(AndroidJUnit4::class)
class F45DayStatusDataTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock)
    private val food = FoodRepository(t.db, t.dayClock)
    private val today = "2026-11-07"

    @After fun close() = t.close()

    private suspend fun row() = t.db.dayStatusDao().all().single { it.logicalDay == today }

    private fun item(kcal: Double = 200.0) = NewItem(
        "סלט",
        150.0,
        kcal,
        5.0,
        10.0,
        8.0,
        app.kalil.core.model.ItemOrigin.MANUAL,
    )

    @Test
    fun `F45_G1 setState, skip, unskip and reopen keep markedComplete in sync and are stamped by the write clock`() =
        runTest {
            assertThat(days.setState(today, DayStateKind.COMPLETE)).isNull() // no row before
            assertThat(row().markedComplete).isTrue()
            val stamp1 = row().updatedAt
            days.setState(today, DayStateKind.PARTIAL)
            assertThat(listOf(row().state, row().markedComplete)).containsExactly(DayStateKind.PARTIAL, false).inOrder()
            assertThat(row().updatedAt).isGreaterThan(stamp1)
            days.setState(today, DayStateKind.FASTED)
            assertThat(row().markedComplete).isTrue()
            days.skip(today, setOf(MealSlot.DINNER, MealSlot.LUNCH))
            assertThat(row().skippedSlots).isEqualTo("LUNCH,DINNER")
            days.unskip(today, setOf(MealSlot.LUNCH))
            assertThat(row().skippedSlots).isEqualTo("DINNER")
            days.reopen(today)
            assertThat(listOf(row().state, row().markedComplete, row().skippedSlots))
                .containsExactly(null, false, "DINNER").inOrder()
            // Undo of the first write resets the row, never tombstones it (G8-29): one live row per day.
            days.restore(today, null)
            assertThat(listOf(row().state, row().skippedSlots, row().deletedAt)).containsExactly(null, "", null)
            assertThat(t.db.dayStatusDao().all()).hasSize(1)
        }

    @Test
    fun `F45_G1 a 1_6 row marked complete is COMPLETE when changed - a skip keeps it complete`() = runTest {
        days.setComplete(today, true) // the 1.6 call
        t.db.dayStatusDao().upsert(row().copy(state = null)) // as 1.6 left it
        days.skip(today, setOf(MealSlot.SNACK))
        assertThat(listOf(row().state, row().markedComplete)).containsExactly(DayStateKind.COMPLETE, true).inOrder()
        days.setComplete(today, false)
        assertThat(listOf(row().state, row().markedComplete)).containsExactly(null, false).inOrder()
    }

    @Test
    fun `F41_E5 logging into a skipped slot clears the skip in the same transaction, its Undo brings it back`() =
        runTest {
            days.skip(today, setOf(MealSlot.SNACK, MealSlot.DINNER))
            val outcome = food.log(LogRequest(FoodSource.MANUAL, listOf(item()), slot = MealSlot.SNACK))
            assertThat(row().skippedSlots).isEqualTo("DINNER")
            food.undo((outcome as LogOutcome.Logged).undo)
            assertThat(row().skippedSlots).isEqualTo("DINNER,SNACK")
        }

    @Test
    fun `A-4 D-94 food on a FASTED day waits for a reopen - then it lands and clears its skip, Undo puts it back`() =
        runTest {
            days.skip(today, setOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER))
            days.setState(today, DayStateKind.FASTED)
            // D-94 (owner 2026-12-04, T612a): a closed day — FASTED too — takes no food until it is reopened.
            org.junit.Assert.assertThrows(app.kalil.data.journal.DayClosedException::class.java) {
                kotlinx.coroutines.runBlocking {
                    food.log(LogRequest(FoodSource.MANUAL, listOf(item()), slot = MealSlot.LUNCH))
                }
            }
            assertThat(row().state).isEqualTo(DayStateKind.FASTED)
            assertThat(t.db.foodEntryDao().all()).isEmpty()
            days.reopen(today)
            val outcome = food.log(LogRequest(FoodSource.MANUAL, listOf(item()), slot = MealSlot.LUNCH))
            assertThat(listOf(row().state, row().markedComplete, row().skippedSlots))
                .containsExactly(null, false, "BREAKFAST,DINNER").inOrder()
            food.undo((outcome as LogOutcome.Logged).undo)
            assertThat(listOf(row().state, row().markedComplete, row().skippedSlots))
                .containsExactly(null, false, "BREAKFAST,LUNCH,DINNER").inOrder()
        }

    @Test
    fun `F45_I1 a food write that rolls back leaves the skip as it was - neither or both`() = runTest {
        days.skip(today, setOf(MealSlot.LUNCH))
        val before = row()
        // A save that can't happen (the row to update is gone) aborts the whole log transaction (007 R7).
        val refused = food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(item()),
                slot = MealSlot.LUNCH,
                save = app.kalil.food.OwnerSave(
                    name = "סלט",
                    parts = listOf(app.kalil.food.LibraryComponent("סלט", 150.0, 200.0, 5.0, 10.0, 8.0)),
                    mode = app.kalil.food.SaveMode.Update("no-such-row"),
                ),
            ),
        )
        assertThat(refused).isInstanceOf(LogOutcome.SaveRefused::class.java)
        assertThat(t.db.foodEntryDao().all()).isEmpty()
        assertThat(row()).isEqualTo(before)
    }

    @Test
    fun `F45_M2 History's one query returns each day's state, skips and photos waiting`() = runTest {
        food.log(
            LogRequest(
                FoodSource.PHOTO,
                emptyList(),
                slot = MealSlot.LUNCH,
                photoPath = "photos/2026/11/p.jpg",
                aiStatus = AiStatus.PENDING,
            ),
        )
        days.skip(today, setOf(MealSlot.BREAKFAST))
        days.setState("2026-11-05", DayStateKind.FASTED)
        days.skip("2026-11-04", setOf(MealSlot.DINNER)) // skip-only day
        t.db.dayStatusDao().upsert(
            app.kalil.data.entity.DayStatusEntity("x", 1, 1, null, "2026-11-03", false), // nothing: left out
        )
        val totals = food.observeDayTotals("2026-11-01").first().associateBy { it.day.toString() }
        assertThat(totals.keys).containsExactly(today, "2026-11-05", "2026-11-04")
        val t7 = totals.getValue(today)
        assertThat(listOf(t7.entries, t7.meals, t7.pendingPhotos, t7.skipped))
            .containsExactly(1, 0, 1, setOf(MealSlot.BREAKFAST)).inOrder()
        assertThat(totals.getValue("2026-11-05").state).isEqualTo(DayStateKind.FASTED)
        assertThat(totals.getValue("2026-11-04").skipped).containsExactly(MealSlot.DINNER)
    }

    @Test
    fun `F45_M3 D8-03 a 1-2 PROPOSED photo is not waiting - History, retention and the fast leave it out`() = runTest {
        food.log(
            LogRequest(
                FoodSource.PHOTO,
                listOf(item()),
                slot = MealSlot.LUNCH,
                photoPath = "photos/2026/11/old.jpg",
                aiStatus = AiStatus.PROPOSED,
            ),
        )
        food.log(
            LogRequest(
                FoodSource.PHOTO,
                emptyList(),
                slot = MealSlot.DINNER,
                photoPath = "photos/2026/11/new.jpg",
                aiStatus = AiStatus.FAILED,
            ),
        )
        val t7 = food.observeDayTotals("2026-11-01").first().single()
        assertThat(t7.pendingPhotos).isEqualTo(1)
        assertThat(t.db.foodEntryDao().waitingPhotos()).containsExactly("photos/2026/11/new.jpg")
        assertThat(t.db.foodEntryDao().waitingPhotoTimesSince(0)).hasSize(1)
    }

    @Test
    fun `F45_E3 the day file carries state, skippedMeals, photosAwaitingDetails and an ESTIMATE source`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        app.kalil.backup.BackupSeed.seed(t.db) // a profile (and a 1.6 "marked complete" row for today)
        food.log(LogRequest(FoodSource.ESTIMATE, listOf(item(640.0)), slot = MealSlot.LUNCH))
        food.log(
            LogRequest(
                FoodSource.PHOTO,
                emptyList(),
                slot = MealSlot.DINNER,
                photoPath = "photos/2026/11/p.jpg",
                aiStatus = AiStatus.PENDING,
            ),
        )
        days.skip(today, setOf(MealSlot.SNACK))
        days.setState(today, DayStateKind.PARTIAL)
        val exporter = DataRepoExporter(
            t.db,
            food,
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, testLocal()) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val files = exporter.export(sinceMillis = null).associate { it.path to String(it.bytes!!) }
        val day = Json.parseToJsonElement(files.getValue("days/2026/11/$today.json")).jsonObject
        assertThat(day["state"]!!.jsonPrimitive.content).isEqualTo("partial")
        assertThat(day["skippedMeals"]!!.jsonArray.map { it.jsonPrimitive.content }).containsExactly("SNACK")
        assertThat(day["photosAwaitingDetails"]!!.jsonPrimitive.content).isEqualTo("1")
        assertThat(day["complete"]!!.jsonPrimitive.content).isEqualTo("false")
        assertThat(day["meals"]!!.jsonArray.map { it.jsonObject["source"]!!.jsonPrimitive.content })
            .contains("ESTIMATE")
    }
}
