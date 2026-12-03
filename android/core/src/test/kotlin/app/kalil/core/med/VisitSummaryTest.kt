package app.kalil.core.med

import app.kalil.core.model.WorkoutType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 009 T566 (FR-RX44, A-10): the visit summary builder and its text, he + en goldens. Invented data only: the
 * medications are „Example injection“ and „Sample tablet“, the user „Example user“.
 */
class VisitSummaryTest {
    private val zone = ZoneId.of("Asia/Jerusalem")

    private fun d(m: Int, day: Int) = LocalDate.of(2026, m, day)

    private fun at(m: Int, day: Int, h: Int, min: Int = 0) =
        LocalDateTime.of(2026, m, day, h, min).atZone(zone).toInstant().toEpochMilli()

    private val injection = SummaryMedInput(
        MedPlan("m1", MedSchedule.WEEKLY, weekday = 4, timeMin = 18 * 60, startDay = d(9, 20)),
        "Example injection",
        MedForm.INJECTION,
        listOf(DoseChange(d(9, 20), "2.5 mg as prescribed"), DoseChange(d(10, 18), "5 mg as prescribed")),
    )
    private val tablet = SummaryMedInput(
        MedPlan("m2", MedSchedule.DAILY, weekday = null, timeMin = 8 * 60, startDay = d(10, 29)),
        "Sample tablet",
        MedForm.PILL,
        listOf(DoseChange(d(10, 29), "1 tablet")),
    )

    private fun dose(med: String, m: Int, day: Int, status: DoseStatus?, takenAt: Long?, site: InjectionSite? = null) =
        SummaryDoseInput(DoseIds.scheduled(med, d(m, day)), med, d(m, day), takenAt, takenAt, status, site)

    private val full = SummaryInput(
        from = d(10, 4),
        to = d(11, 1),
        now = at(11, 2, 10),
        zone = zone,
        name = "Example user",
        questions = "Questions he typed for the visit.",
        medications = listOf(injection, tablet),
        doses = listOf(
            dose("m1", 10, 8, DoseStatus.TAKEN, at(10, 8, 18, 5), InjectionSite.ABDOMEN_R),
            dose("m1", 10, 15, DoseStatus.TAKEN, at(10, 15, 18, 20), InjectionSite.THIGH_L),
            dose("m1", 10, 29, DoseStatus.SKIPPED, null),
            dose("m2", 10, 29, DoseStatus.TAKEN, at(10, 29, 8, 10)),
            dose("m2", 10, 31, DoseStatus.TAKEN, at(10, 31, 8, 0)),
            dose("m2", 11, 1, DoseStatus.TAKEN, at(11, 1, 9, 30)),
        ),
        // A-10: off Monday 19.10 to Friday 23.10 — Thursday's due is neither due nor unmarked.
        offRanges = listOf(OffRange(at(10, 19, 10), at(10, 23, 9))),
        trend = mapOf(d(10, 4) to 98.0, d(10, 11) to 96.6, d(10, 18) to 95.4, d(10, 25) to 94.3, d(11, 1) to 93.2),
        eating =
            (4..10).map { SummaryEatingDay(d(10, it), 1700, if (it % 2 == 0) 120.0 else 80.0, true, true, false) } +
                SummaryEatingDay(d(10, 11), 900, 40.0, complete = false, logged = true, low = false) +
                SummaryEatingDay(d(10, 12), 800, 50.0, complete = true, logged = true, low = true),
        proteinTargetG = 110.0,
        waterMl = mapOf(d(10, 4) to 2000, d(10, 5) to 1500, d(10, 6) to 0),
        waterGoalMl = 2500,
        walking = listOf(
            SummaryWalkWeek(d(10, 4), 80, 60),
            SummaryWalkWeek(d(10, 11), 95, 75),
            SummaryWalkWeek(d(10, 18), 60, 90),
            SummaryWalkWeek(d(10, 25), 100, 90),
        ),
        workouts = listOf(
            d(10, 5) to WorkoutType.RUN,
            d(10, 7) to WorkoutType.GYM,
            d(10, 9) to WorkoutType.HOME,
            d(10, 20) to WorkoutType.WALK,
        ),
        steps = mapOf(d(10, 4) to 8000, d(10, 5) to 6000),
        symptoms = listOf(
            SymptomLog(d(9, 30), Symptom.HEADACHE, Severity.MILD),
            SymptomLog(d(10, 9), Symptom.NAUSEA, Severity.MILD),
            SymptomLog(d(10, 10), Symptom.NAUSEA, Severity.MODERATE),
            SymptomLog(d(10, 16), Symptom.VOMITING, Severity.SEVERE),
        ),
        tasks = listOf(
            SummaryTaskInput(MedTaskKind.BLOOD_TEST, null, d(10, 12), doneDay = d(10, 12)),
            SummaryTaskInput(MedTaskKind.FOLLOW_UP, null, d(11, 10), doneDay = null),
            SummaryTaskInput(MedTaskKind.OTHER, "Order supplies", null, doneDay = null),
        ),
    )

    @Test
    fun `an empty range - every section says unknown, never 0`() {
        val s = VisitSummary.build(SummaryInput(d(10, 4), d(10, 10), at(10, 11, 9), zone))
        assertThat(s.medications).isEmpty()
        assertThat(s.weight).isNull()
        assertThat(s.water).isNull()
        assertThat(s.eating.avgKcal).isNull()
        assertThat(s.eating.proteinDays).isNull()
        assertThat(s.activity.walkAvgMin).isNull()
        assertThat(s.activity.stepsAvg).isNull()
        val text = VisitSummaryText.render(s, EnSummaryStrings, zone)
        listOf("No weight data", "No complete days", "No water data", "No walking data", "No step data").forEach {
            assertThat(text).contains(it)
        }
        assertThat(text).doesNotContain(" 0 kcal")
        assertThat(text).endsWith("Made from self-logging in an app. Not medical advice.\n")
    }

    @Test
    fun `F52_B1 no weights - the weight section says so, the rest still counts`() {
        val s = VisitSummary.build(full.copy(trend = emptyMap()))
        assertThat(s.weight).isNull()
        assertThat(s.eating.avgKcal).isEqualTo(1588) // 7 × 1700 + 800 over 8 complete days, the open day left out
        assertThat(s.eating.completeDays).isEqualTo(8)
        assertThat(s.eating.proteinDays).isEqualTo(4)
        assertThat(s.eating.lowDays).isEqualTo(1)
        assertThat(s.eating.loggedDays).isEqualTo(9)
    }

    @Test
    fun `F52_M1 a dose change mid-range - the text in effect at the start, then the change with its day`() {
        val s = VisitSummary.build(full)
        assertThat(s.medications.first().timeline).containsExactly(
            DoseChange(d(9, 20), "2.5 mg as prescribed"),
            DoseChange(d(10, 18), "5 mg as prescribed"),
        ).inOrder()
        val later = VisitSummary.build(full.copy(from = d(10, 25)))
        assertThat(later.medications.first().timeline).containsExactly(DoseChange(d(10, 18), "5 mg as prescribed"))
    }

    @Test
    fun `several medications - each its own X of Y, an off week is not counted, unmarked is listed neutrally`() {
        val s = VisitSummary.build(full)
        val (inj, tab) = s.medications
        assertThat(inj.taken to inj.due).isEqualTo(2 to 3) // 8.10, 15.10 taken; 22.10 off; 29.10 skipped
        assertThat(tab.taken to tab.due).isEqualTo(3 to 4) // 30.10 unmarked
        assertThat(s.doses.filter { it.kind == DoseLineKind.UNMARKED }.map { it.date }).containsExactly(d(10, 30))
        assertThat(s.doses.none { it.date == d(10, 22) }).isTrue()
        assertThat(s.offRanges).containsExactly(d(10, 19) to d(10, 23))
    }

    @Test
    fun `F52_M2 two medications, one ended in the range - both listed, the ended one with its day`() {
        val ended = full.medications.last().let { it.copy(plan = it.plan.copy(endedDay = d(10, 31))) }
        val s = VisitSummary.build(full.copy(medications = listOf(full.medications.first(), ended)))
        assertThat(s.medications.map { it.endedDay }).containsExactly(null, d(10, 31)).inOrder()
        val text = VisitSummaryText.render(s, EnSummaryStrings, full.zone)
        assertThat(text.lines().filter { "ended on 31.10.2026" in it }).hasSize(1)
        assertThat(VisitSummaryText.render(s, HeSummaryStrings, full.zone)).contains("הסתיים ב-31.10.2026")
    }

    @Test
    fun `F52_B2 the fast-loss line needs 3 weeks of more than 1 percent a week`() {
        assertThat(VisitSummary.build(full).weight!!.fastLoss).isTrue()
        val twoWeeks = full.trend.filterKeys { it <= d(10, 18) }
        assertThat(VisitSummary.build(full.copy(trend = twoWeeks)).weight!!.fastLoss).isFalse()
        val slow = full.trend.mapValues { (day, _) -> if (day == d(11, 1)) 95.0 else 98.0 }
        assertThat(VisitSummary.build(full.copy(trend = slow)).weight!!.fastLoss).isFalse()
    }

    @Test
    fun `a range across DST - every daily due once, at its own time`() {
        // Israel falls back Sun 25.10 02:00: a 03:30 daily due (before the 04:00 day start) lands once a logical day.
        val early = SummaryMedInput(
            MedPlan("m3", MedSchedule.DAILY, null, timeMin = 3 * 60 + 30, startDay = d(10, 20)),
            "Sample tablet",
            MedForm.PILL,
            listOf(DoseChange(d(10, 20), "1 tablet")),
        )
        val s = VisitSummary.build(SummaryInput(d(10, 22), d(10, 28), at(11, 2, 10), zone, medications = listOf(early)))
        assertThat(s.medications.single().due).isEqualTo(7)
        assertThat(s.doses.map { it.date }).containsExactlyElementsIn((22..28).map { d(10, it) }).inOrder()
        assertThat(s.doses.map { it.at!! }.zipWithNext { a, b -> b - a }.toSet())
            .containsExactly(24 * 3_600_000L, 25 * 3_600_000L)
    }

    @Test
    fun `a due still open (under 4 hours, no answer) is not counted yet`() {
        val s = VisitSummary.build(full.copy(to = d(11, 2), now = at(11, 2, 10), doses = full.doses))
        assertThat(s.medications[1].due).isEqualTo(4) // 29.10–1.11; 2.11 08:00 still open at 10:00 → not counted
        val later = VisitSummary.build(full.copy(to = d(11, 2), now = at(11, 2, 12, 1)))
        assertThat(later.medications[1].due).isEqualTo(5)
    }

    @Test
    fun `F52_G1 the text in English matches its golden file - every section in order`() = golden("en", EnSummaryStrings)

    @Test
    fun `F52_G1 the text in Hebrew matches its golden file - every section in order`() = golden("he", HeSummaryStrings)

    private fun golden(lang: String, strings: SummaryStrings) {
        val text = VisitSummaryText.render(VisitSummary.build(full), strings, zone)
        val file = File("src/test/resources/visit-summary/summary-$lang.golden.txt")
        if (System.getenv("UPDATE_GOLDEN") == "1") file.writeText(text) // re-record only on purpose, then review
        assertThat(text).isEqualTo(file.readText())
    }
}
