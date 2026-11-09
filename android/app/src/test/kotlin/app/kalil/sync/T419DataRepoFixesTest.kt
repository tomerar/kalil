package app.kalil.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupService
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** T419 fixes A, D4-08 (data-repo-layout): a drink item in the day file carries its `drink` code. */
@RunWith(AndroidJUnit4::class)
class T419DataRepoFixesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok

    @After fun close() = t.close()

    @Test
    fun `D4-08 the day file names each drink item's drink - a Claude latte and a drinks-diary juice`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        app.kalil.backup.BackupSeed.seed(t.db) // his profile: the day files need it
        val food = FoodRepository(t.db, t.dayClock)
        val exporter = DataRepoExporter(
            t.db,
            food,
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, testLocal()) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val latte = NewItem("Latte", null, 120.0, 6.0, 9.0, 6.0, ItemOrigin.AI, drink = "coffee_milk", ml = 250.0)
        val toast = NewItem("Toast", 60.0, 160.0, 5.0, 30.0, 2.0, ItemOrigin.AI)
        food.log(LogRequest(FoodSource.CLAUDE, listOf(toast, latte), aiStatus = AiStatus.CONFIRMED))
        food.logDrink(DrinkRequest("juice", 200, "Juice"))

        val files = exporter.export(sinceMillis = null).associate { it.path to String(it.bytes!!) }
        val day = Json.parseToJsonElement(files.getValue("days/2026/11/2026-11-07.json")).jsonObject
        val items = day.getValue("meals").jsonArray.flatMap { it.jsonObject.getValue("items").jsonArray }
            .associate { it.jsonObject.getValue("name").jsonPrimitive.content to it.jsonObject["drink"] }
        assertThat(items.getValue("Latte")?.jsonPrimitive?.content).isEqualTo("coffee_milk")
        assertThat(items.getValue("Juice")?.jsonPrimitive?.content).isEqualTo("juice")
        assertThat(items["Toast"].let { it == null || it == JsonNull }).isTrue()
    }
}
