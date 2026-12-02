package app.kalil.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.PhotoStore
import com.google.common.truth.Truth.assertThat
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

/** T049: app-owned kalil-data files follow contracts/data-repo-layout.md. Clock: 2026-11-07 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class DataRepoExporterTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()

    @After fun close() = t.close()

    @Test
    fun `exports profile, today's day file (contract keys), now, summary, replies and the daily snapshot`() = runTest {
        BackupSeed.seed(t.db)
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    tmp.newFile("s.preferences_pb").also { it.delete() }
                },
            )
        val local = testLocal()
        val exporter =
            DataRepoExporter(
                t.db,
                FoodRepository(t.db, t.dayClock),
                BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) {
                    error("no folder")
                },
                PhotoStore(ctx, t.dayClock),
                settings,
                t.dayClock,
                app.kalil.habits.CravingTimer(ctx, t.dayClock),
            )

        // T090: a weekly summary goes to summaries/weekly/<ISO week>.md (the seed's unreadable one is skipped).
        t.db.weeklySummaryDao().upsert(
            app.kalil.data.entity.WeeklySummaryEntity(
                "ws2",
                5,
                5,
                null,
                "2026-10-25",
                app.kalil.coach.WeeklySummary.json.encodeToString(
                    app.kalil.core.coach.WeeklyStats.serializer(),
                    app.kalil.core.coach.WeeklyStats(5, 1900, 4, 110, 6, "2/3", 7000, -0.4),
                ),
                "Good week.",
                5,
            ),
        )
        val files = exporter.export(sinceMillis = null).associate { it.path to String(it.bytes!!) }
        assertThat(files.getValue("summaries/weekly/2026-W44.md")).contains("Good week.")
        assertThat(files.keys.filter { it.startsWith("summaries/weekly/") }).hasSize(1)
        assertThat(files.keys).containsAtLeast(
            "profile.json",
            "state/now.json",
            "days/2026/11/2026-11-07.json",
            "days/2026/11/2026-11-06.json",
            "summaries/latest.md",
            "snapshot/latest.json",
            "replies/2026-11-07T14:02-lunch-oil.json",
        )
        val day = Json.parseToJsonElement(files.getValue("days/2026/11/2026-11-07.json")).jsonObject
        assertThat(
            day.keys,
        ).containsAtLeast(
            "day",
            "targetKcal",
            "eatenKcal",
            "proteinG",
            "meals",
            "waterMl",
            "waterGoalMl",
            "weightKg",
            "complete",
        )
        assertThat(day["eatenKcal"]!!.jsonPrimitive.content).isEqualTo("330") // tombstoned snack excluded
        assertThat(day["waterMl"]!!.jsonPrimitive.content).isEqualTo("250")
        assertThat(day["weightKg"]!!.jsonPrimitive.content).isEqualTo("92.4")
        val meal = day["meals"]!!.jsonArray.single().jsonObject
        assertThat(meal["photo"]!!.jsonPrimitive.content).isEqualTo("photos/2026/11/e1.jpg")
        assertThat(meal["updatedAt"]!!.jsonPrimitive.content.toLong()).isGreaterThan(0L) // T257 (A3)
        assertThat(meal["claudeReviewed"]!!.jsonPrimitive.content).isEqualTo("true") // dedupeKey correction:e1
        val profile = Json.parseToJsonElement(files.getValue("profile.json")).jsonObject
        assertThat(profile["language"]!!.jsonPrimitive.content).isEqualTo("he")
        assertThat(profile["calorieFloorKcal"]!!.jsonPrimitive.content).isEqualTo("1500")
        // T251 (A2): Claude knows the owner's quiet hours and when the daily summary is due.
        assertThat(profile["quietHours"]!!.jsonObject["start"]!!.jsonPrimitive.content).isEqualTo("22:30")
        assertThat(profile["dailySummaryAt"]!!.jsonPrimitive.content).isEqualTo("22:00")
        // T555 D8-04 (FR-E45): when the evening close-day check really rings — no meal nudges after it.
        assertThat(profile["closeDayAt"]!!.jsonPrimitive.content).isEqualTo("21:00")
        val reply = Json.parseToJsonElement(files.getValue("replies/2026-11-07T14:02-lunch-oil.json")).jsonObject
        assertThat(reply["outcome"]!!.jsonPrimitive.content).isEqualTo("IGNORED")

        // Nothing changed since now → only the always-files (+ today/yesterday); no snapshot after it was pushed.
        local.advancePushCursor(null, t.clock.millis(), snapshot = true)
        val again = exporter.export(sinceMillis = t.clock.millis()).map { it.path }
        assertThat(again).doesNotContain("snapshot/latest.json")
        assertThat(again).doesNotContain("replies/2026-11-07T14:02-lunch-oil.json")

        // SM-D-04: any change after it → the snapshot goes with this push, not up to a day later.
        val since = t.clock.millis()
        t.advance(60_000)
        val w = t.db.weightEntryDao().all().single()
        t.db.weightEntryDao().upsert(w.copy(kg = 92.1, updatedAt = t.clock.millis()))
        val changed = exporter.export(sinceMillis = since).associate { it.path to String(it.bytes!!) }
        assertThat(changed.keys).contains("snapshot/latest.json")
        assertThat(changed.getValue("snapshot/latest.json")).contains("92.1")
    }
}
