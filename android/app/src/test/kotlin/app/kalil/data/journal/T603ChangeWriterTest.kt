package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Role
import app.kalil.core.journal.Source
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.entity.ChangeJournalEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.habits.HabitsRepository
import app.kalil.movement.MovementRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 T603 (FR-H40, H41, H47; A-1…A-5, A-20): one writer. Every user write is exactly one change group with its area,
 * kind and source; Undo reverts that group; a revert of the revert is the redo; a write path outside `ChangeWriter` is
 * caught (runtime completeness probe, A-4).
 */
@RunWith(AndroidJUnit4::class)
class T603ChangeWriterTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)
    private val water = WaterRepository(t.db.waterEntryDao(), t.dayClock, stamps, changes)
    private val weight = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, stamps, changes)
    private val movement = MovementRepository(t.db, t.dayClock, stamps, changes)
    private val habits = HabitsRepository(t.db, t.dayClock, stamps, changes = changes)

    @After fun close() = t.close()

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun groups(): Map<String, List<ChangeJournalEntity>> =
        t.db.changeJournalDao().all().groupBy { it.groupId }

    private suspend fun logRice() = (
        food.log(
            LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH),
        ) as LogOutcome.Logged
    ).undo

    private suspend fun edit(entry: app.kalil.data.repo.EntryWithItems) =
        assertThat(
            food.saveIfUnchanged(entry.entry.id, entry.version()) { cur ->
                cur.entry.copy(mealSlot = MealSlot.DINNER) to cur.items.map { it.copy(kcal = 300.0) }
            },
        ).isTrue()

    @Test
    fun `F62_G2 a food log is one FOOD ADD group from the app, and its Undo event knows it`() = runTest {
        val undo = logRice()
        val g = groups()
        assertThat(g).hasSize(1)
        val rows = g.values.single()
        assertThat(rows.map { it.area }.toSet()).containsExactly(Area.FOOD)
        assertThat(rows.map { it.kind }.toSet()).containsExactly(Kind.ADD)
        assertThat(rows.map { it.source }.toSet()).containsExactly(Source.APP)
        assertThat(rows.filter { it.role == Role.ROW }.map { it.tableName })
            .containsAtLeast(JournalTables.FOOD_ENTRY, JournalTables.FOOD_ITEM)
        assertThat(rows.first().madeDay).isEqualTo("2026-11-07")
        assertThat(undo.groupId).isEqualTo(g.keys.single())
    }

    @Test
    fun `F62_M1 Undo reverts the group, the revert is a REVERT group, and reverting that is the redo`() = runTest {
        val undo = logRice()
        assertThat(food.undo(undo)).isTrue()
        assertThat(food.get(undo.entryId)!!.entry.deletedAt).isNotNull()
        val revert = groups().values.single { it.first().kind == Kind.REVERT }
        assertThat(revert.first().revertsGroupId).isEqualTo(undo.groupId)

        val redo = food.revertGroup(revert.first().groupId)
        assertThat(redo).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(food.get(undo.entryId)!!.entry.deletedAt).isNull()
        assertThat(food.get(undo.entryId)!!.items.single().name).isEqualTo("Rice")
        assertThat(groups()).hasSize(3)
    }

    @Test
    fun `F62_B1 FR-H41 a group whose rows changed since is not reverted - nothing is written`() = runTest {
        val undo = logRice()
        val entry = food.get(undo.entryId)!!
        edit(entry)
        val before = groups().size
        val r = food.revertGroup(undo.groupId!!)
        assertThat(r).isInstanceOf(RevertResult.Changed::class.java)
        assertThat(groups()).hasSize(before)
        assertThat(food.get(undo.entryId)!!.entry.deletedAt).isNull()
    }

    @Test
    fun `F64_G3 A-10 a notification Undo reverts the change that wrote the row - a pre-1_9 row is left to the old path`() =
        runTest {
            val cup = app.kalil.data.repo.DrinkRequest(app.kalil.core.food.DrinkCatalog.WATER, 250, "Water")
            food.logDrink(cup)
            assertThat(food.revertWrites(JournalTables.WATER_ENTRY, listOf(cup.id))).isEmpty()
            assertThat(t.db.waterEntryDao().get(cup.id)!!.deletedAt).isNotNull()
            assertThat(groups().values.map { it.first().kind }).containsExactly(Kind.ADD, Kind.REVERT)
            assertThat(
                food.revertWrites(JournalTables.WATER_ENTRY, listOf("logged-by-1.8")),
            ).containsExactly("logged-by-1.8")
        }

    @Test
    fun `F64_G1 A-5 the source comes from the entry point's context`() = runTest {
        withContext(ChangeSource(Source.WIDGET)) { water.add(250) }
        withContext(ChangeSource(Source.NOTIFICATION)) {
            habits.checkIn("e1", app.kalil.core.model.CheckInReason.HUNGRY)
        }
        val bySource = groups().values.associate { it.first().area to it.first().source }
        assertThat(bySource).containsExactly(Area.WATER, Source.WIDGET, Area.DAY, Source.NOTIFICATION)
    }

    @Test
    fun `F62_I1 A-1 nested changes join the outer group - one user action is one group`() = runTest {
        changes.change {
            water.add(250)
            weight.logToday(84.2)
        }
        assertThat(groups()).hasSize(1)
    }

    @Test
    fun `a change that writes nothing, or writes the same values, journals nothing`() = runTest {
        changes.change { }
        water.softDelete("missing")
        assertThat(groups()).isEmpty()
    }

    @Test
    fun `F64_G2 A-20 a Health Connect sync run is one group with its source`() = runTest {
        withContext(ChangeSource(Source.HEALTH_CONNECT)) {
            weight.logDays(
                mapOf("2026-11-05" to 85.0, "2026-11-06" to 84.6),
                app.kalil.core.model.MeasureSource.HEALTH_CONNECT,
            )
        }
        val g = groups().values.single()
        assertThat(g).hasSize(2)
        assertThat(g.map { it.source }.toSet()).containsExactly(Source.HEALTH_CONNECT)
        assertThat(g.first().area).isEqualTo(Area.WEIGHT)
    }

    @Test
    fun `an upsert over an existing row keeps its pre-image - revert puts the old kg back`() = runTest {
        weight.logToday(85.0)
        weight.logToday(84.2) // the same live row of the day, updated in place
        val edit = groups().values.single { g -> g.single().beforeJson != null }
        assertThat(changes.revert(edit.first().groupId)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(t.db.weightEntryDao().forDay("2026-11-07")!!.kg).isEqualTo(85.0)
    }

    @Test
    fun `R2 Undo and redo from the bar recompute the fast in the same transaction (D-54, A-2)`() = runTest {
        t.db.fastingConfigDao().upsert(
            app.kalil.data.entity.FastingConfigEntity(
                createdAt = 0,
                updatedAt = 0,
                mode = app.kalil.core.model.FastingMode.INTERMITTENT,
                windowStartMin = 8 * 60,
                windowEndMin = 20 * 60,
            ),
        )
        t.advance(9 * 3_600_000L) // 22:00, inside tonight's fast
        val undo = logRice()
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(app.kalil.core.model.FastStatus.BROKEN_EARLY)
        t.advance(60_000)
        val journal = ChangeJournalRepository(t.db, changes)
        val undone = journal.revert(undo.groupId!!) as RevertResult.Reverted
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(app.kalil.core.model.FastStatus.ACTIVE)
        t.advance(60_000)
        assertThat(journal.revert(undone.groupId)).isInstanceOf(RevertResult.Reverted::class.java) // the redo
        assertThat(t.db.fastLogDao().all().single().status).isEqualTo(app.kalil.core.model.FastStatus.BROKEN_EARLY)
    }

    @Test
    fun `R2 a medication Undo from the bar refreshes the crash mask (R7)`() = runTest {
        app.kalil.med.MedNames.resetForTest()
        val med = app.kalil.med.MedicationRepository(t.db, t.dayClock, stamps, changes)
        val task = med.newTask(app.kalil.core.med.MedTaskKind.OTHER).copy(title = "Quandatix clinic")
        med.saveTask(task)
        assertThat(app.kalil.med.MedNames.current).contains("Quandatix clinic")
        val group = groups().keys.single()
        assertThat(ChangeJournalRepository(t.db, changes).revert(group)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(app.kalil.med.MedNames.current).doesNotContain("Quandatix clinic")
        app.kalil.med.MedNames.resetForTest()
    }

    @Test
    fun `R4 Undo of a weigh-in's delete on a day weighed again refuses - one live weigh-in per day`() = runTest {
        val old = weight.logToday(82.0)
        weight.deleteWeight(old.id)
        val delete = groups().values.single { g -> g.first().kind == Kind.DELETE }.first().groupId
        val fresh = weight.logToday(81.5)
        assertThat(fresh.id).isNotEqualTo(old.id)
        val before = groups().size
        val r = ChangeJournalRepository(t.db, changes).revert(delete)
        val clash = app.kalil.core.journal.RowKey(JournalTables.WEIGHT_ENTRY, fresh.id)
        assertThat(r).isEqualTo(RevertResult.Changed(listOf(clash))) // „נערך אחרי זה“ opens today's weigh-in
        assertThat(groups()).hasSize(before) // nothing written
        val live = t.db.weightEntryDao().all().filter { it.deletedAt == null }
        assertThat(live.map { it.id }).containsExactly(fresh.id)
        // Once the newer one is gone, the Undo works again.
        weight.deleteWeight(fresh.id)
        assertThat(changes.revert(delete)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(t.db.weightEntryDao().all().filter { it.deletedAt == null }.map { it.id }).containsExactly(old.id)
    }

    @Test
    fun `R9 A-20 redo of an undone Claude import refuses while the same answer is logged again`() = runTest {
        fun claude() = LogRequest(FoodSource.CLAUDE, listOf(rice), slot = MealSlot.LUNCH, fingerprint = "fp-r9")
        val a = (food.log(claude()) as LogOutcome.Logged).undo
        assertThat(food.undo(a)).isTrue()
        val undone = groups().values.single { it.first().kind == Kind.REVERT }.first().groupId
        val b = (food.log(claude()) as LogOutcome.Logged).undo // shared again: an undone import doesn't count
        val r = changes.revert(undone) // „הוסף שוב“ on the first one
        val live = app.kalil.core.journal.RowKey(JournalTables.FOOD_ENTRY, b.entryId)
        assertThat(r).isEqualTo(RevertResult.Changed(listOf(live))) // never two live copies of one answer
        assertThat(t.db.foodEntryDao().all().filter { it.deletedAt == null }.map { it.id }).containsExactly(b.entryId)
    }

    @Test
    fun `F64_I1 A-4 every user write path writes inside a change - no stray write reaches a journaled table`() = runTest {
        val probe = StrayProbe(t.db)
        val undo = logRice()
        val entry = food.get(undo.entryId)!!
        edit(entry)
        food.softDelete(undo.entryId)
        food.restore(undo.entryId)
        val cup = water.add(250)
        water.softDelete(cup)
        water.restore(cup)
        val w = weight.logToday(84.2)
        weight.deleteWeight(w.id)
        weight.restore(w.id)
        days.skip("2026-11-07", setOf(MealSlot.BREAKFAST))
        days.setComplete("2026-11-07", true)
        days.reopen("2026-11-07")
        val workout = movement.logWorkout(app.kalil.core.model.WorkoutType.WALK, 20, null, null)
        movement.deleteWorkout(workout)
        movement.restoreWorkout(workout)
        habits.checkIn(undo.entryId, app.kalil.core.model.CheckInReason.HUNGRY)
        food.undo(undo)
        assertThat(probe.strays()).isEmpty()
        assertThat(groups().size).isAtLeast(16)
        // …and the probe is live: a write that bypasses the writer is caught.
        t.db.waterEntryDao().upsert(t.db.waterEntryDao().get(cup)!!.copy(ml = 300, updatedAt = stamps.stamp()))
        assertThat(probe.strays()).containsExactly("UPDATE water_entry")
    }

    @Test
    fun `R16 a Claude round between the snap and its Undo doesn't block it - the photo goes`() = runTest {
        food.snap(app.kalil.data.repo.SnapRequest("p1", "photos/p1.jpg", MealSlot.LUNCH))
        val snap = t.db.changeJournalDao().all().single().groupId
        food.roundRefs(listOf("p1")) { "round-1" }
        assertThat(t.db.foodEntryDao().get("p1")!!.claudeRef).isEqualTo("round-1")
        assertThat(changes.revert(snap)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(t.db.foodEntryDao().get("p1")!!.deletedAt).isNotNull()
    }

    @Test
    fun `R14 A-4 the library, medication, micro-workout and meal-move writes are changes too - no stray write`() =
        runTest {
            val probe = StrayProbe(t.db)
            val library = app.kalil.food.LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
            val med = app.kalil.med.MedicationRepository(t.db, t.dayClock, stamps, changes)
            val saved = library.saveFood(
                app.kalil.food.MyFoodDraft(
                    app.kalil.core.food.FoodDefinition(
                        "Yogurt",
                        app.kalil.core.food.FoodBasis.PER_100G,
                        100.0,
                        app.kalil.core.food.Nutrients(60.0, 1.0, 1.0, 1.0),
                    ),
                ),
            )!!
            library.setFavorite(saved.id, true)
            library.log(saved.id, MealSlot.LUNCH)
            val task = med.newTask(app.kalil.core.med.MedTaskKind.BLOOD_TEST, "2026-11-20")
            med.saveTask(task)
            med.setDone(task.id, true)
            val now = t.dayClock.nowMillis()
            habits.moveWindow(
                app.kalil.data.entity.MealWindowEntity("w", now, now, null, "Lunch", MealSlot.LUNCH, 700, 800),
            )
            val ex = movement.allExercises().first()
            movement.logMicro(ex.id, app.kalil.core.model.MicroStatus.DONE)
            assertThat(probe.strays()).isEmpty()
        }
}

/**
 * A-4 runtime completeness probe (tests only): TEMP triggers that note every write to a journaled table made while no
 * change is recording (`cj_on` empty) — a write path that bypasses [ChangeWriter].
 */
class StrayProbe(private val db: app.kalil.data.KalilDatabase) {
    init {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TEMP TABLE IF NOT EXISTS cj_on (x INTEGER)")
        sql.execSQL("CREATE TEMP TABLE IF NOT EXISTS stray (tbl TEXT, op TEXT)")
        JournalTables.ALL.forEach { tbl ->
            listOf("INSERT", "UPDATE", "DELETE").forEach { op ->
                sql.execSQL(
                    "CREATE TEMP TRIGGER IF NOT EXISTS stray_${op}_$tbl AFTER $op ON `$tbl` " +
                        "WHEN NOT EXISTS (SELECT 1 FROM cj_on) BEGIN INSERT INTO stray VALUES ('$tbl', '$op'); END",
                )
            }
        }
    }

    fun strays(): List<String> = db.openHelper.writableDatabase.query("SELECT tbl, op FROM stray").use { c ->
        buildList { while (c.moveToNext()) add("${c.getString(1)} ${c.getString(0)}") }
    }
}
