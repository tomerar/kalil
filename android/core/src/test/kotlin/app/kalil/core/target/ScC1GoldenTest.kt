package app.kalil.core.target

import app.kalil.core.day.DayStateKind
import app.kalil.core.trend.WeightPoint
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 013 SC-C1 (T646a, A-28): today's adaptive targets for a 60-day owner-like fixture, pinned BEFORE 1.9.3 touches
 * [AdaptiveTdee]. The golden file was recorded from the 1.9.2 code; existing profiles must keep getting exactly these
 * numbers. Never re-record it to make a change pass (`UPDATE_GOLDEN=1` exists only for a new, reviewed fixture).
 */
class ScC1GoldenTest {
    /** One fixture row: `day,date,kg,source,meals,kcal,state,pendingPhotos`. */
    private data class FixtureDay(
        val date: LocalDate,
        val kg: Double?,
        val typed: Boolean,
        val meals: Int,
        val kcal: Int,
        val state: DayStateKind?,
        val pendingPhotos: Int,
    )

    private data class Profile(
        val name: String,
        val mode: Mode,
        val goal: Double,
        val pace: Double,
        val floor: Int,
        val estimate: Int,
        val target: Int,
    )

    private val fixture = File("src/test/resources/sc-c1/fixture-60d.csv").readLines()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { line ->
            val c = line.split(',')
            FixtureDay(
                date = LocalDate.parse(c[1]),
                kg = c[2].takeIf { it.isNotEmpty() }?.toDouble(),
                typed = c[3] == "M",
                meals = c[4].toInt(),
                kcal = c[5].toInt(),
                state = c[6].takeIf { it.isNotEmpty() }?.let { DayStateKind.valueOf(it) },
                pendingPhotos = c[7].toInt(),
            )
        }

    private val end = LocalDate.of(2026, 12, 6) // Sunday after the last fixture day
    private val first = fixture.first().date

    private val profiles = listOf(
        Profile("A", Mode.LOSS, 80.0, 0.5, 1500, 2600, 2050),
        Profile("B", Mode.LOSS, 80.0, 1.0, 1800, 2600, 1800),
        Profile("C", Mode.MAINTENANCE, 91.0, 0.0, 1500, 2500, 2500),
        Profile("D", Mode.LOSS, 80.0, 0.5, 1500, 2600, 2400),
    )

    private val intake = fixture.filter { it.meals > 0 || it.state != null }.map {
        DayIntake(it.date, it.kcal, it.meals, it.state == DayStateKind.COMPLETE, it.state, it.pendingPhotos)
    }
    private val weights = fixture.mapNotNull { d -> d.kg?.let { WeightPoint(d.date, it) } }
    private val confirmed = fixture.filter { it.kg != null && it.typed }.map { it.date }.toSet()

    private fun input(today: LocalDate, p: Profile, estimate: Int, target: Int) = AdaptiveInput(
        today = today,
        intake = intake,
        weights = weights,
        previousEstimateKcal = estimate,
        previousTargetKcal = target,
        mode = p.mode,
        goalWeightKg = p.goal,
        paceKgPerWeek = p.pace,
        calorieFloorKcal = p.floor,
        confirmedDays = confirmed,
    )

    private fun render(r: AdaptiveResult): String = when (r) {
        is AdaptiveResult.NotEnoughData ->
            "not-enough complete=${r.completeDays} required=${r.required} history=${r.historyDays} " +
                "weighins=${r.weighIns}"
        is AdaptiveResult.Updated ->
            "updated observed=${r.observedKcal} estimate=${r.estimateKcal} target=${r.targetKcal} " +
                "reason=${r.reason} trend=${r.trendChangeKg} complete=${r.completeDays} " +
                "maintenance=${r.proposeMaintenance} regain=${r.regainAlert}"
    }

    /** The whole replay: each profile chained over the Sundays (as the app does), then a daily sweep for A. */
    private fun replay(adapt: (AdaptiveInput) -> AdaptiveInput = { it }): List<String> {
        val out = mutableListOf<String>()
        val days = generateSequence(first.plusDays(AdaptiveTdee.MIN_HISTORY_DAYS.toLong())) { it.plusDays(1) }
            .takeWhile { !it.isAfter(end) }.toList()
        for (p in profiles) {
            var estimate = p.estimate
            var target = p.target
            for (today in days.filter { it.dayOfWeek == DayOfWeek.SUNDAY }) {
                val r = AdaptiveTdee.weekly(adapt(input(today, p, estimate, target)))
                out += "weekly ${p.name} $today prev=$estimate/$target -> ${render(r)}"
                if (r is AdaptiveResult.Updated) {
                    estimate = r.estimateKcal
                    target = r.targetKcal
                }
            }
        }
        val a = profiles.first()
        for (today in days) {
            out += "daily A $today -> ${render(AdaptiveTdee.weekly(adapt(input(today, a, a.estimate, a.target))))}"
        }
        return out
    }

    private val golden = File("src/test/resources/sc-c1/adaptive-golden.txt")

    @Test
    fun `F74_G1 SC-C1 A-28 the 60-day fixture gives today's AdaptiveResult list, byte for byte`() {
        val text = replay().joinToString("\n", postfix = "\n")
        if (System.getenv("UPDATE_GOLDEN") == "1" && !golden.exists()) golden.writeText(text) // first record only
        assertThat(text).isEqualTo(golden.readText())
    }

    /**
     * 013 T646 (A-28, A-1): the same golden, byte for byte, with the new `planStart` input — null, 400 days ago, and
     * the reinstall + Merge restore case (profile re-created today, weights from day 0 → [AdaptiveTdee.planStart]).
     */
    @Test
    fun `F74_G1 SC-C1 A-28 planStart null, 400 days ago and the Merge restore case give the golden, byte for byte`() {
        val merge = AdaptiveTdee.planStart(end, first, null)
        listOf(null, end.minusDays(400), merge).forEach { plan ->
            val text = replay { it.copy(planStart = plan) }.joinToString("\n", postfix = "\n")
            assertThat(text).isEqualTo(golden.readText())
        }
    }

    @Test
    fun `SC-C1 an existing plan never reads EARLY_WEEKS`() {
        for (today in generateSequence(first.plusDays(14)) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }) {
            val r = AdaptiveTdee.weekly(input(today, profiles.first(), 2600, 2050).copy(planStart = end.minusDays(400)))
            if (r is AdaptiveResult.NotEnoughData) assertThat(r.reason).isEqualTo(NotEnoughReason.DATA)
        }
    }

    @Test
    fun `SC-C1 the fixture is what the golden says - 60 days, some updates, some not-enough`() {
        assertThat(fixture).hasSize(60)
        val lines = replay()
        assertThat(lines.count { "updated" in it }).isGreaterThan(10)
        assertThat(lines.count { "not-enough" in it }).isGreaterThan(0)
    }
}
