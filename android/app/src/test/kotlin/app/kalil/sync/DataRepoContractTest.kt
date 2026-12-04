package app.kalil.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.entity.CheckInEntity
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
import app.kalil.habits.CravingTimer
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * DR-01 / DD-B03 contract test: every field the examples in contracts/data-repo-layout.md show (day file,
 * state/now.json) is present in what the exporter writes — read straight from the doc, so the doc and the
 * code can't drift apart silently. Clock: 2026-11-07 13:00 Bangkok (inside the seed's 12:00–20:00 window).
 */
@RunWith(AndroidJUnit4::class)
class DataRepoContractTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After fun close() = t.close()

    private fun TestScope.exporter(): DataRepoExporter {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        return DataRepoExporter(
            t.db,
            FoodRepository(t.db, t.dayClock),
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, testLocal()) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            CravingTimer(ctx, t.dayClock),
        )
    }

    private suspend fun seedAndExport(scope: TestScope): Map<String, JsonObject> {
        BackupSeed.seed(t.db)
        val now = t.clock.millis()
        t.db.checkInDao().upsert(CheckInEntity("c2", now, now, null, now, CheckInReason.HUNGRY, "e1"))
        CravingTimer(ctx, t.dayClock).start()
        return scope.exporter().export(sinceMillis = null)
            .filter { it.path.endsWith(".json") }
            .associate { it.path to Json.parseToJsonElement(String(it.bytes!!)).jsonObject }
    }

    @Test
    fun `DR-01 every day-file field in the contract is exported`() = runTest {
        val day = seedAndExport(this).getValue("days/2026/11/2026-11-07.json")
        assertHasKeys("day file", example("## Day file"), day)
    }

    @Test
    fun `DD-B03 every now-json field in the contract is exported`() = runTest {
        val now = seedAndExport(this).getValue("state/now.json")
        assertHasKeys("now.json", example("## Right now"), now)
    }

    @Test
    fun `DR-01 fasting is an object, trend and check-in are filled, profile and now carry fasting and timers`() =
        runTest {
            val files = seedAndExport(this)
            val day = files.getValue("days/2026/11/2026-11-07.json")
            val fasting = day.getValue("fasting").jsonObject
            assertThat(fasting["mode"]!!.jsonPrimitive.content).isEqualTo("INTERMITTENT")
            assertThat(fasting["window"]!!.jsonPrimitive.content).isEqualTo("12:00-20:00")
            assertThat(fasting["status"]!!.jsonPrimitive.content).isEqualTo("EATING")
            assertThat(day["trendKg"]!!.jsonPrimitive.content).isEqualTo("92.4")
            val meal = day.getValue("meals").jsonArray.single().jsonObject
            assertThat(meal["checkIn"]!!.jsonPrimitive.content).isEqualTo("HUNGRY")
            assertThat(day["fluidsMl"]!!.jsonPrimitive.content).isEqualTo("250")

            val profile = files.getValue("profile.json").getValue("fasting").jsonObject
            assertThat(profile["mode"]!!.jsonPrimitive.content).isEqualTo("INTERMITTENT")
            assertThat(profile["preset"]!!.jsonPrimitive.content).isEqualTo("16:8")

            val now = files.getValue("state/now.json")
            val timers = now.getValue("timers").jsonObject
            assertThat(timers.getValue("fast").jsonObject.keys).containsExactly("start", "plannedEnd")
            assertThat(timers["cravingWaitEndsAt"]!!.jsonPrimitive.content).startsWith("2026-11-07T13:10")
        }

    @Test
    fun `DR-B04 now-json counts legacy photo entries awaiting manual entry, no pendingPhotos`() = runTest {
        val now = seedAndExport(this).getValue("state/now.json")
        assertThat(now.keys).doesNotContain("pendingPhotos")
        // The seed's only live entry today is CONFIRMED → nothing waits.
        assertThat(now["photosAwaitingManualEntry"]!!.jsonPrimitive.content).isEqualTo("0")
    }

    @Test
    fun `DR-09 the day file complete flag follows the adaptive target rule`() = runTest {
        BackupSeed.seed(t.db)
        // Today marked complete by the owner (the seed's ≤ 1.6 mark sits on an earlier day since T612a).
        val now = t.clock.millis()
        t.db.dayStatusDao().upsert(app.kalil.data.entity.DayStatusEntity("d-today", now, now, null, "2026-11-07", true))
        val t0 = t.clock.millis() - DAY_MS
        // Yesterday: two meals, 1800 kcal ≥ 60 % of the 2540 weekly target, never marked complete.
        listOf("y1", "y2").forEach { id ->
            t.db.foodEntryDao().upsert(
                FoodEntryEntity(id, t0, t0, null, t0, 420, "2026-11-06", MealSlot.LUNCH, FoodSource.MANUAL),
            )
            t.db.foodItemDao().upsert(
                FoodItemEntity("$id-i", t0, t0, null, id, "Rice", 300.0, 900.0, 20.0, 150.0, 20.0, ItemOrigin.MANUAL),
            )
        }
        val files = exporter().export(sinceMillis = null).associate { it.path to String(it.bytes!!) }

        fun complete(day: String) = Json.parseToJsonElement(files.getValue("days/2026/11/$day.json"))
            .jsonObject["complete"]!!.jsonPrimitive.content
        assertThat(complete("2026-11-06")).isEqualTo("true") // enough logged: complete without the mark
        assertThat(complete("2026-11-07")).isEqualTo("true") // 330 kcal, but marked complete by the owner
    }

    @Test
    fun `DR-09 a day with too little logged and no mark is not complete`() = runTest {
        BackupSeed.seed(t.db)
        val status = t.db.dayStatusDao().all().single()
        t.db.dayStatusDao().upsert(status.copy(deletedAt = t.clock.millis(), updatedAt = t.clock.millis()))
        val today = exporter().export(sinceMillis = null).single { it.path == "days/2026/11/2026-11-07.json" }
        val day = Json.parseToJsonElement(String(today.bytes!!)).jsonObject
        assertThat(day["complete"]!!.jsonPrimitive.content).isEqualTo("false") // one meal, 330 kcal
    }

    /** Every key of [doc] is in [actual]; nested objects (and the first element of arrays) are checked too. */
    private fun assertHasKeys(path: String, doc: JsonObject, actual: JsonObject) {
        for ((key, docValue) in doc) {
            assertWithMessage("$path.$key missing").that(actual.keys).contains(key)
            nested(docValue, actual.getValue(key))?.let { (d, a) -> assertHasKeys("$path.$key", d, a) }
        }
    }

    private fun nested(doc: JsonElement, actual: JsonElement): Pair<JsonObject, JsonObject>? = when {
        actual is JsonNull -> null
        doc is JsonObject && actual is JsonObject -> doc to actual
        doc is JsonArray && actual is JsonArray && doc.isNotEmpty() && actual.isNotEmpty() ->
            (doc.first() as? JsonObject)?.let { d -> (actual.first() as? JsonObject)?.let { d to it } }
        else -> null
    }

    /** The first ```json block after [heading] in the contract. */
    private fun example(heading: String): JsonObject {
        val doc = File(CONTRACT).readText()
        val section = doc.substring(doc.indexOf(heading).also { check(it >= 0) { "$heading not in contract" } })
        val start = section.indexOf("```json") + "```json".length
        return Json.parseToJsonElement(section.substring(start, section.indexOf("```", start))).jsonObject
    }

    private companion object {
        /** Unit tests run in android/app. */
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val CONTRACT = "../../specs/001-mvp-core/contracts/data-repo-layout.md"
    }
}
