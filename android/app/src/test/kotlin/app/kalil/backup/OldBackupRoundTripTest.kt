package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.claude.ClaudeMealParse
import app.kalil.core.claude.ClaudeMealParser
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.SkillFixtures
import app.kalil.data.TestDb
import app.kalil.data.repo.ClaudeReplace
import app.kalil.data.repo.DrinkEdit
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.EditOutcome
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.ReplaceOutcome
import app.kalil.data.settings.CupSetting
import app.kalil.data.settings.PortableSettings
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * T417 (kalil-migration, SC-L4): a real 1.3.0 backup (format v1, schema 2 — the persona files as 1.3.0 wrote them,
 * frozen under `fixtures/v1.3/`) restores into schema 3, takes the new 1.4 features (a caloric drink, an edited and
 * moved 1.3 meal and drink, a Claude meal re-shared with a correction) and goes through a v2 backup and a second
 * restore with nothing lost: every table identical, counts match.
 */
@RunWith(AndroidJUnit4::class)
class OldBackupRoundTripTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val cups =
        listOf(CupSetting("c1", "Glass", "water", 250, 0), CupSetting("c2", "Latte", "coffee_milk", 300, 1))

    @After fun close() = t.close()

    private fun fixture(name: String) = File("src/test/resources/fixtures/v1.3/$name.json").readText()

    private fun serializer(db: TestDb) = BackupSerializer(
        db.db,
        db.clock,
        appVersion = "1.4.0",
        deviceId = "t417",
        portableSettings = { PortableSettings(cups = cups) },
        appId = "app.kalil.beta",
        installId = "t417-install",
    )

    /** Live (not deleted) rows per table in the fixture's own JSON, as 1.3.0 wrote it. */
    private fun liveCounts(text: String): Map<String, Int> {
        val data = Json.parseToJsonElement(text).jsonObject.getValue("data").jsonObject
        return data.filterValues { it is kotlinx.serialization.json.JsonArray }.mapValues { (_, v) ->
            v.jsonArray.count { r ->
                r.jsonObject["deletedAt"]?.jsonPrimitive?.content.let { it == null || it == "null" }
            }
        }
    }

    private suspend fun dbCounts(db: TestDb): Map<String, Int> {
        val s = serializer(db).snapshot()
        return mapOf(
            "foodEntries" to s.foodEntries.count { it.deletedAt == null },
            "foodItems" to s.foodItems.count { it.deletedAt == null },
            "waterEntries" to s.waterEntries.count { it.deletedAt == null },
            "weightEntries" to s.weightEntries.count { it.deletedAt == null },
            "workoutLogs" to s.workoutLogs.count { it.deletedAt == null },
            "stepDays" to s.stepDays.size,
            "mealWindows" to s.mealWindows.size,
            "checkIns" to s.checkIns.size,
            "libraryFoods" to s.libraryFoods.count { it.deletedAt == null },
        )
    }

    private fun meal(block: String, ref: String) = ClaudeMealParser.parse(SkillFixtures.answer(block, ref)) as
        ClaudeMealParse.Meal

    @Test
    fun `T417 SC-L4 every 1_3 backup restores into schema 3 with its counts and the new columns' defaults`() = runTest {
        for (name in listOf("steady-30-days", "messy-logger")) {
            val text = fixture(name)
            TestDb().let { db ->
                try {
                    val s = serializer(db)
                    val parsed = s.parse(text)
                    assertWithMessage(name).that(parsed.meta.formatVersion).isEqualTo(1)
                    assertWithMessage(name).that(parsed.meta.schemaVersion).isEqualTo(2)
                    s.restore(parsed, RestoreMode.REPLACE)
                    val old = liveCounts(text)
                    val now = dbCounts(db)
                    now.forEach { (table, n) ->
                        assertWithMessage("$name $table").that(n).isEqualTo(old.getValue(table))
                    }
                    // G1/G5 defaults: 1.3 drinks are water with no food link; 1.3 meals carry no Claude columns.
                    db.db.waterEntryDao().all().forEach {
                        assertThat(it.drink).isEqualTo("water")
                        assertThat(it.foodEntryId).isNull()
                    }
                    db.db.foodEntryDao().all().forEach {
                        assertThat(it.claudeRef).isNull()
                        assertThat(it.claudeFingerprint).isNull()
                        assertThat(it.copiedFromId).isNull()
                    }
                    db.db.foodItemDao().all().forEach { assertThat(it.ml).isNull() }
                } finally {
                    db.close()
                }
            }
        }
    }

    @Test
    fun `T417 SC-L4 a 1_3 backup, the 1_4 features on it, backup v2 and restore again - nothing lost`() = runTest {
        val old = fixture("steady-30-days")
        serializer(t).run { restore(parse(old), RestoreMode.REPLACE) }
        val restored = dbCounts(t)

        // 1. A caloric drink (G13): +1 drink, +1 linked food entry.
        val latte = food.logDrink(DrinkRequest("coffee_milk", 250, "Coffee with milk")) as DrinkOutcome.Logged
        assertThat(latte.foodEntryId).isNotNull()

        // 2. Edit and move a 1.3 meal (yesterday's): amount halved in the sheet, then moved to dinner today.
        val oldMeal = t.db.foodEntryDao().all().first { it.logicalDay == "2026-11-06" && it.deletedAt == null }
        val e = food.get(oldMeal.id)!!
        val edited = food.saveIfUnchanged(
            e.entry.id,
            e.entry.updatedAt,
            EntryEdit(e.entry.mealSlot, e.items.map { it.copy(grams = it.grams?.div(2), kcal = it.kcal / 2) }),
        )
        assertThat(edited).isInstanceOf(EditOutcome.Saved::class.java)
        food.move(listOf(oldMeal.id), CopyPlan.Target(LocalDate.of(2026, 11, 7), MealSlot.DINNER))!!
        val moved = food.get(oldMeal.id)!!
        assertThat(moved.entry.logicalDay).isEqualTo("2026-11-07")
        assertThat(moved.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(moved.kcal).isWithin(1e-9).of(e.kcal / 2)

        // ... and a 1.3 drink (plain water) edited into juice: its calories appear as food (G13).
        val oldDrink = t.db.waterEntryDao().all().first { it.deletedAt == null }
        food.editDrink(oldDrink.id, DrinkEdit("juice", 200, "Juice"))!!
        assertThat(t.db.waterEntryDao().get(oldDrink.id)!!.foodEntryId).isNotNull()

        // 3. A Claude meal, corrected in Claude and re-shared with the same ref: updated, not doubled (G10).
        val first = meal(SkillFixtures.apples, "apples-k7q2xz")
        val logged = food.log(
            LogRequest(
                FoodSource.CLAUDE,
                SkillFixtures.items(first),
                MealSlot.SNACK,
                aiStatus = AiStatus.CONFIRMED,
                fingerprint = first.fingerprint,
                claudeRef = first.ref,
                learn = true,
            ),
        )
        val id = (logged as LogOutcome.Logged).entryId
        t.advance(60_000)
        val fixed = meal(SkillFixtures.applesFixed, "apples-k7q2xz")
        val match = food.claudeMatch("apples-k7q2xz").live!!
        val replaced = food.replaceClaude(
            ClaudeReplace(id, match.entry.updatedAt, SkillFixtures.items(fixed), fixed.fingerprint),
        )
        assertThat(replaced).isInstanceOf(ReplaceOutcome.Replaced::class.java)
        assertThat(t.db.foodEntryDao().all().count { it.claudeRef == "apples-k7q2xz" }).isEqualTo(1)
        assertThat(food.get(id)!!.items.single().qty).isEqualTo(2.0)
        // A 1.3 meal (no ref) is never matched by a ref (B13).
        assertThat(food.claudeMatch("e-1").live).isNull()

        val before = dbCounts(t)
        // + the latte's food, the juice's food (the edited 1.3 water) and the Claude meal
        assertThat(before.getValue("foodEntries")).isEqualTo(restored.getValue("foodEntries") + 3)
        assertThat(before.getValue("waterEntries")).isEqualTo(restored.getValue("waterEntries") + 1) // latte
        val snapshot = serializer(t).snapshot()
        val todayKcal = food.observeDay("2026-11-07").first().sumOf { it.kcal }
        val todayMl = t.db.waterEntryDao().observeTotal("2026-11-07").first()

        // 4. Back up (format v2) and restore into a new phone: identical tables, counts match, settings travel.
        val v2 = serializer(t).export()
        val target = TestDb()
        try {
            val s2 = serializer(target)
            val parsed = s2.parse(v2)
            assertThat(parsed.meta.formatVersion).isEqualTo(FormatConverters.CURRENT)
            assertThat(parsed.meta.schemaVersion).isEqualTo(BackupSerializer.BACKUP_SCHEMA) // 011 A-7
            assertThat(parsed.data.settings!!.cups).isEqualTo(cups)
            s2.restore(parsed, RestoreMode.REPLACE)
            assertThat(dbCounts(target)).isEqualTo(before)
            val again = s2.snapshot()
            assertThat(again.foodEntries.sortedBy { it.id }).isEqualTo(snapshot.foodEntries.sortedBy { it.id })
            assertThat(again.foodItems.sortedBy { it.id }).isEqualTo(snapshot.foodItems.sortedBy { it.id })
            assertThat(again.waterEntries.sortedBy { it.id }).isEqualTo(snapshot.waterEntries.sortedBy { it.id })
            assertThat(again.libraryFoods.sortedBy { it.id }).isEqualTo(snapshot.libraryFoods.sortedBy { it.id })
            assertThat(again.weightEntries.sortedBy { it.id }).isEqualTo(snapshot.weightEntries.sortedBy { it.id })
            assertThat(again.workoutLogs.sortedBy { it.id }).isEqualTo(snapshot.workoutLogs.sortedBy { it.id })
            assertThat(again.profile).isEqualTo(snapshot.profile)
            val f2 = FoodRepository(target.db, target.dayClock)
            assertThat(f2.observeDay("2026-11-07").first().sumOf { it.kcal }).isWithin(1e-9).of(todayKcal)
            assertThat(target.db.waterEntryDao().observeTotal("2026-11-07").first()).isEqualTo(todayMl)
            // The re-shared Claude meal still updates by its ref after the round trip (claudeRef travelled).
            assertThat(f2.claudeMatch("apples-k7q2xz").live!!.entry.id).isEqualTo(id)
            // The drink ↔ food links travelled: deleting the latte takes its calories on the new phone too.
            f2.deleteDrink(latte.undo.entryId)
            assertThat(f2.get(latte.foodEntryId!!)!!.entry.deletedAt).isNotNull()

            // 5. Restoring the same v2 file again (merge) adds nothing: no duplicates.
            serializer(t).run { restore(parse(v2), RestoreMode.MERGE) }
            assertThat(dbCounts(t)).isEqualTo(before)
        } finally {
            target.close()
        }
    }
}
