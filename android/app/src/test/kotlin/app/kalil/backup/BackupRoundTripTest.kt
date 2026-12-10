package app.kalil.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/** contracts/backup-format.md › Tests (required). */
@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    private val source = TestDb()
    private val target = TestDb()

    @After fun close() {
        source.close()
        target.close()
    }

    private fun serializer(t: TestDb) = BackupSerializer(t.db, t.clock, appVersion = "0.1.0", deviceId = "device-1")

    @Test
    fun `round trip - export, wipe, import (replace) gives an identical database`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export()

        val envelope = Json.parseToJsonElement(text).jsonObject
        assertThat(envelope["app"]!!.jsonPrimitive.content).isEqualTo("kalil")
        // G1: v5 since 1.9.7 (016); on purpose (T722): was v4
        assertThat(envelope["formatVersion"]!!.jsonPrimitive.content).isEqualTo("5")
        assertThat(envelope["checksum"]!!.jsonPrimitive.content).hasLength(64)

        val restored = serializer(target).run { restore(parse(text), RestoreMode.REPLACE) }
        assertThat(restored.totalRecords).isEqualTo(25) // + life mode + weekly story (DB v2)
        assertThat(serializer(target).snapshot()).isEqualTo(serializer(source).snapshot())
    }

    @Test
    fun `F02_E4 the appearance object travels in the backup and is absent in older ones`() = runTest {
        BackupSeed.seed(source.db)
        val chosen = app.kalil.data.settings.AppearanceSettings(theme = "SUNSET", mode = "LIGHT", contrast = "MEDIUM")
        val text = BackupSerializer(source.db, source.clock, "0.8.0", "d", appearance = { chosen }).export()
        assertThat(serializer(target).parse(text).data.appearance).isEqualTo(chosen)
        val old = serializer(source).export() // an export without it (older app)
        assertThat(serializer(target).parse(old).data.appearance).isNull()
    }

    @Test
    fun `replace wipes local-only rows`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export()
        target.db.waterEntryDao().upsert(
            app.kalil.data.entity.WaterEntryEntity("local-only", 1, 1, null, 1, 0, "2026-11-08", 500),
        )
        serializer(target).run { restore(parse(text), RestoreMode.REPLACE) }
        assertThat(target.db.waterEntryDao().all().map { it.id }).containsExactly("w1")
    }

    @Test
    fun `merge keeps newer local edits and local-only rows, takes newer backup rows`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export()
        BackupSeed.seed(target.db)
        val newerLocal = target.db.weightEntryDao().all().single().copy(kg = 91.0, updatedAt = BackupSeed.T + 100)
        target.db.weightEntryDao().upsert(newerLocal)
        target.db.waterEntryDao().upsert(
            app.kalil.data.entity.WaterEntryEntity("local-only", 1, 1, null, 1, 0, "2026-11-08", 500),
        )
        val olderLocalLibrary = target.db.libraryFoodDao().all().single().copy(
            useCount = 1,
            updatedAt =
                BackupSeed.T - 5,
        )
        target.db.libraryFoodDao().upsert(olderLocalLibrary)

        serializer(target).run { restore(parse(text), RestoreMode.MERGE) }

        assertThat(target.db.weightEntryDao().all().single().kg).isEqualTo(91.0)
        assertThat(target.db.waterEntryDao().all().map { it.id }).containsExactly("w1", "local-only")
        assertThat(target.db.libraryFoodDao().all().single().useCount).isEqualTo(3)
    }

    @Test
    fun `corrupted checksum is rejected with a clear reason`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export().replace("92.4", "93.4")
        val e = assertThrows(BackupException::class.java) { serializer(target).parse(text) }
        assertThat(e.reason).isEqualTo(BackupException.Reason.CHECKSUM_MISMATCH)
    }

    @Test
    fun `not a kalil file, broken json and newer format are rejected`() = runTest {
        val s = serializer(target)
        assertThat(assertThrows(BackupException::class.java) { s.parse("{nope") }.reason)
            .isEqualTo(BackupException.Reason.INVALID_JSON)
        assertThat(assertThrows(BackupException::class.java) { s.parse("{\"app\":\"other\"}") }.reason)
            .isEqualTo(BackupException.Reason.NOT_KALIL)
        BackupSeed.seed(source.db)
        val current = "\"formatVersion\":${FormatConverters.CURRENT}"
        val future = serializer(source).export().replace(current, "\"formatVersion\":99")
        assertThat(assertThrows(BackupException::class.java) { s.parse(future) }.reason)
            .isEqualTo(BackupException.Reason.NEWER_FORMAT)
    }

    @Test
    fun `checksum ignores formatting - pretty printed file still verifies`() = runTest {
        BackupSeed.seed(source.db)
        val compact = serializer(source).export()
        val pretty = Json { prettyPrint = true }.encodeToString(
            kotlinx.serialization.json.JsonElement.serializer(),
            Json.parseToJsonElement(compact),
        )
        serializer(target).run { restore(parse(pretty), RestoreMode.REPLACE) }
        assertThat(serializer(target).snapshot()).isEqualTo(serializer(source).snapshot())
    }

    @Test
    fun `merge matches per-day rows by day, not only by id (no silent skip, one live weight per day)`() = runTest {
        BackupSeed.seed(source.db)
        val text = serializer(source).export()
        // Target logged the same day independently (different ids).
        target.db.stepDayDao().upsert(app.kalil.data.entity.StepDayEntity("local-s", 1, 1, null, "2026-11-07", 100))
        target.db.weightEntryDao().upsert(
            app.kalil.data.entity.WeightEntryEntity("local-w", 1, 1, null, "2026-11-07", 95.0),
        )
        serializer(target).run { restore(parse(text), RestoreMode.MERGE) }
        assertThat(target.db.stepDayDao().all().single().steps).isEqualTo(7400) // backup is newer
        val liveWeights = target.db.weightEntryDao().all().filter { it.deletedAt == null }
        assertThat(liveWeights.map { it.kg }).containsExactly(92.4)
    }

    @Test
    fun `F08_R1 merge keeps one weekly target per week (the week key, not only the id)`() = runTest {
        BackupSeed.seed(source.db) // week of 2026-11-01, target 1990
        val text = serializer(source).export()
        target.db.targetHistoryDao().upsert(
            app.kalil.data.entity.TargetHistoryEntity(
                "local-t",
                1,
                1,
                null,
                "2026-11-01",
                2400,
                1800,
                10,
                "UPDATED",
                1,
            ),
        )
        serializer(target).run { restore(parse(text), RestoreMode.MERGE) }
        val weeks = target.db.targetHistoryDao().all().filter { it.deletedAt == null }
        assertThat(weeks.map { it.weekStart }).containsExactly("2026-11-01")
        assertThat(weeks.single().targetKcal).isEqualTo(1990) // backup row is newer
    }

    @Test
    fun `F02_R3 merge keeps one weekly summary per week (v0_7_0 review M2)`() = runTest {
        BackupSeed.seed(source.db) // summary ws1 for the week of 2026-11-01
        val text = serializer(source).export()
        target.db.weeklySummaryDao().upsert(
            app.kalil.data.entity.WeeklySummaryEntity("local-ws", 1, 1, null, "2026-11-01", "{}", null, 1),
        )
        serializer(target).run { restore(parse(text), RestoreMode.MERGE) }
        val weeks = target.db.weeklySummaryDao().all().filter { it.deletedAt == null }
        assertThat(weeks.map { it.weekStart }).containsExactly("2026-11-01")
    }

    /** 60 daily weigh-ins losing 0.5 kg a week to [day] and four weeks of targets (one formula-only). */
    private suspend fun seedPaceAndWeeks(day: java.time.LocalDate) {
        (0L until 60L).forEach { back ->
            val d = day.minusDays(back)
            source.db.weightEntryDao().upsert(
                app.kalil.data.entity.WeightEntryEntity(
                    "w$back",
                    1,
                    1,
                    null,
                    d.toString(),
                    92.0 - 0.5 / 7 * (59 - back),
                ),
            )
        }
        listOf(
            28L to "UPDATED;observed=2600;trend=-0.50",
            21L to "EARLY_WEEKS;weighins=3",
            14L to "UPDATED;observed=2450",
            7L to "UPDATED;observed=2380;trend=-0.40",
        ).forEachIndexed { i, (back, reason) ->
            val tdee = reason.substringAfter("observed=", "").substringBefore(';').toIntOrNull() ?: 2200
            source.db.targetHistoryDao().upsert(
                app.kalil.data.entity.TargetHistoryEntity(
                    "t$i",
                    1,
                    1,
                    null,
                    day.minusDays(back).toString(),
                    tdee,
                    1900,
                    7,
                    reason,
                    1,
                ),
            )
        }
    }

    /** What Progress and the Calories full view compute from [t]'s rows: the weight state and the MONTH burn line. */
    private suspend fun paceAndLine(t: TestDb, today: java.time.LocalDate) = run {
        val profile = t.db.profileDao().get()!!
        val history = t.db.targetHistoryDao().all()
        val state = app.kalil.ui.progress.ProgressViewModel.build(
            t.db.weightEntryDao().all(),
            profile.goalWeightKg,
            profile.mode,
            history,
            today,
        )
        val days = (0L until 60L).associate { b ->
            val d = today.minusDays(b)
            d to app.kalil.core.chart.DayInput.calories(app.kalil.core.history.DayTotals(d, 1800, 3, 3, false), 1900.0)
        }
        val points = app.kalil.core.chart.ChartSeries.series(days, today, app.kalil.core.chart.ChartRange.MONTH)
        state to app.kalil.core.chart.ChartSeries.energy(points, app.kalil.ui.progress.learnedWeeks(history))
    }

    @Test
    fun `F87 R1 F88 R1 a restore gives the same pace, date and burn line - computed, never stored`() = runTest {
        val today = java.time.LocalDate.of(2026, 11, 7)
        BackupSeed.seed(source.db) // the profile: LOSS, goal 80 kg
        source.db.weightEntryDao().clear()
        source.db.targetHistoryDao().clear()
        seedPaceAndWeeks(today)
        val (before, line) = paceAndLine(source, today)
        assertThat(before.goalDate).isInstanceOf(app.kalil.core.target.GoalDate.OnDate::class.java)
        assertThat(line.filterNotNull().toSet()).containsExactly(2600.0, 2450.0, 2380.0) // learned weeks only

        serializer(target).run { restore(parse(serializer(source).export()), RestoreMode.REPLACE) }
        val (after, restoredLine) = paceAndLine(target, today)
        assertThat(after.pace).isEqualTo(before.pace)
        assertThat(after.goalDate).isEqualTo(before.goalDate)
        assertThat(after.paceTooFast).isEqualTo(before.paceTooFast)
        assertThat(restoredLine).isEqualTo(line)
    }

    @Test
    fun `orphan items are skipped instead of aborting the whole restore`() = runTest {
        BackupSeed.seed(source.db)
        val parsed = serializer(source).run { parse(export()) }
        val broken = parsed.copy(
            data = parsed.data.copy(
                foodItems = parsed.data.foodItems +
                    parsed.data.foodItems.first().copy(id = "orphan", entryId = "missing-entry"),
            ),
        )
        val report = serializer(target).restore(broken, RestoreMode.REPLACE)
        assertThat(report.skippedOrphans).isEqualTo(1)
        assertThat(target.db.foodItemDao().all().map { it.id }).containsExactly("i1", "i2")
    }
}
