package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * T560 (009 FR-RX01, RX07, RX10, RX11, RX13, RX18, RX19; A-2, A-10, A-12): the module's pure model. Fixtures use
 * invented names only („תרופה לדוגמה“, dose „כפי שנרשם“) — never anything personal.
 */
class MedModelTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val h = 60L * 60_000L
    private val thursday = LocalDate.of(2026, 12, 3) // a Thursday

    private fun at(d: LocalDate, hh: Int, mm: Int = 0, z: ZoneId = zone) =
        LocalDateTime.of(d, LocalTime.of(hh, mm)).atZone(z).toInstant().toEpochMilli()

    private val weekly = MedPlan(
        id = "m1",
        schedule = MedSchedule.WEEKLY,
        weekday = 4,
        timeMin = 18 * 60,
        startDay = LocalDate.of(2026, 11, 1),
    )
    private val daily = MedPlan(
        id = "p1",
        schedule = MedSchedule.DAILY,
        weekday = null,
        timeMin = 8 * 60,
        startDay = LocalDate.of(2026, 11, 1),
    )

    private fun answer(plan: MedPlan, date: LocalDate, status: DoseStatus? = DoseStatus.TAKEN) =
        DoseMark(DoseIds.scheduled(plan.id, date), plan.id, status)

    // ---- codecs ------------------------------------------------------------------------------------------------

    @Test
    fun `sitesOff codec drops unknown names and never fails`() {
        assertThat(SitesOff.decode("ARM_R,ARM_L,ELBOW,,ARM_R")).containsExactly(
            InjectionSite.ARM_R,
            InjectionSite.ARM_L,
        )
        assertThat(SitesOff.encode(setOf(InjectionSite.ARM_L, InjectionSite.ABDOMEN_R))).isEqualTo("ABDOMEN_R,ARM_L")
        assertThat(SitesOff.decode("")).isEmpty()
        // A-12: a new medication starts with the arms off.
        assertThat(SitesOff.DEFAULT_OFF).containsExactly(InjectionSite.ARM_R, InjectionSite.ARM_L)
    }

    @Test
    fun `doseChanges codec reads its own output and drops bad rows, never fails`() {
        val changes = listOf(DoseChange(LocalDate.of(2026, 11, 12), "כפי שנרשם"))
        assertThat(DoseChanges.decode(DoseChanges.encode(changes))).isEqualTo(changes)
        assertThat(DoseChanges.decode("[{\"fromDay\":\"bad\",\"text\":\"x\"},{\"fromDay\":\"2026-11-01\"}]")).isEmpty()
        assertThat(DoseChanges.decode("not json")).isEmpty()
        assertThat(DoseChanges.decode("[]")).isEmpty()
    }

    @Test
    fun `dose id is the medication and the local due date (A-2)`() {
        assertThat(DoseIds.scheduled("m1", thursday)).isEqualTo("dose-m1-2026-12-03")
        assertThat(DoseIds.dueDate("dose-m1-2026-12-03", "m1")).isEqualTo(thursday)
        assertThat(DoseIds.dueDate("0b7d3c1e-uuid", "m1")).isNull()
        assertThat(DoseIds.dueDate("dose-m2-2026-12-03", "m1")).isNull()
    }

    // ---- dues --------------------------------------------------------------------------------------------------

    @Test
    fun `F47_E1 weekly dues across the DST weeks - one each Thursday at 18_00 local, never two, never none`() {
        // Israel: spring forward Fri 2027-03-26, fall back Sun 2027-10-31; US: Sun 2027-03-14 / Sun 2027-11-07.
        listOf(zone, ZoneId.of("America/New_York"), ZoneId.of("Europe/London")).forEach { z ->
            val from = at(LocalDate.of(2027, 3, 1), 0, z = z)
            val to = at(LocalDate.of(2027, 11, 30), 0, z = z)
            val dues = DoseSchedule.dues(weekly, from, to, z, 4)
            val thursdays = generateSequence(LocalDate.of(2027, 3, 4)) { it.plusWeeks(1) }
                .takeWhile { it.isBefore(LocalDate.of(2027, 11, 30)) }.toList()
            assertThat(dues.map { it.date }).containsExactlyElementsIn(thursdays).inOrder()
            dues.forEach {
                val local = java.time.Instant.ofEpochMilli(it.at).atZone(z)
                assertThat(local.toLocalTime()).isEqualTo(LocalTime.of(18, 0))
            }
        }
    }

    @Test
    fun `daily dues follow the logical day and a time before the day start lands on the next calendar morning`() {
        val dues = DoseSchedule.dues(daily, at(thursday, 4), at(thursday.plusDays(2), 4), zone, 4)
        assertThat(dues.map { it.date }).containsExactly(thursday, thursday.plusDays(1)).inOrder()
        val night = daily.copy(timeMin = 1 * 60 + 30)
        val due = DoseSchedule.dues(night, at(thursday, 4), at(thursday.plusDays(1), 4), zone, 4).single()
        assertThat(due.date).isEqualTo(thursday)
        assertThat(due.at).isEqualTo(at(thursday.plusDays(1), 1, 30))
    }

    @Test
    fun `no dues before the start day, after the end day, or for a NONE schedule`() {
        val started = weekly.copy(startDay = thursday.plusDays(1))
        assertThat(DoseSchedule.dues(started, at(thursday, 0), at(thursday.plusDays(1), 0), zone, 4)).isEmpty()
        val ended = weekly.copy(endedDay = thursday.minusDays(1))
        assertThat(DoseSchedule.dues(ended, at(thursday, 0), at(thursday.plusDays(1), 0), zone, 4)).isEmpty()
        val none = weekly.copy(schedule = MedSchedule.NONE)
        assertThat(DoseSchedule.dues(none, at(thursday, 0), at(thursday.plusDays(8), 0), zone, 4)).isEmpty()
        assertThat(DoseSchedule.next(none, at(thursday, 0), zone, 4)).isNull()
    }

    @Test
    fun `next is the first due after now`() {
        assertThat(DoseSchedule.next(weekly, at(thursday, 17), zone, 4)!!.at).isEqualTo(at(thursday, 18))
        assertThat(DoseSchedule.next(weekly, at(thursday, 18), zone, 4)!!.date).isEqualTo(thursday.plusWeeks(1))
        assertThat(DoseSchedule.next(daily, at(thursday, 9), zone, 4)!!.date).isEqualTo(thursday.plusDays(1))
    }

    // ---- state -------------------------------------------------------------------------------------------------

    private fun state(
        plan: MedPlan,
        now: Long,
        marks: List<DoseMark> = emptyList(),
        off: List<OffRange> = emptyList(),
    ) =
        DoseSchedule.state(plan, marks, now, zone, 4, off)

    @Test
    fun `F47_G1 state - due from the logical day start until 4 h after, answered with a row`() {
        val lastWeek = listOf(answer(weekly, thursday.minusWeeks(1)))
        assertThat(state(weekly, at(thursday, 3), lastWeek)).isInstanceOf(DoseState.Answered::class.java) // Wednesday
        val due = state(weekly, at(thursday, 9))
        assertThat(due).isInstanceOf(DoseState.Due::class.java)
        assertThat((due as DoseState.Due).dose.id).isEqualTo("dose-m1-2026-12-03")
        assertThat(state(weekly, at(thursday, 21, 59))).isInstanceOf(DoseState.Due::class.java)
        val answered = state(weekly, at(thursday, 18, 5), listOf(answer(weekly, thursday)))
        val dose = DoseSchedule.dueOn(weekly, thursday, zone, 4)!!
        assertThat(answered).isEqualTo(DoseState.Answered(dose, DoseStatus.TAKEN))
    }

    @Test
    fun `F47_B3 weekly unmarked from due plus 4 h until the next due, then gone`() {
        val unmarked = state(weekly, at(thursday, 22, 30))
        assertThat(unmarked).isInstanceOf(DoseState.Unmarked::class.java)
        // 010 FR-L40: until the next due is asked about (12 h before it), so the two never overlap.
        assertThat((unmarked as DoseState.Unmarked).until).isEqualTo(at(thursday.plusWeeks(1), 6))
        assertThat(state(weekly, at(thursday.plusDays(3), 12))).isInstanceOf(DoseState.Unmarked::class.java)
        // The next Thursday: the new due, the old one is history („לא סומן“).
        val next = state(weekly, at(thursday.plusWeeks(1), 9))
        assertThat((next as DoseState.Due).dose.date).isEqualTo(thursday.plusWeeks(1))
    }

    @Test
    fun `F47_G2 daily unmarked from due plus 4 h until the logical day ends`() {
        assertThat(state(daily, at(thursday, 12, 1))).isInstanceOf(DoseState.Unmarked::class.java)
        val u = state(daily, at(thursday.plusDays(1), 2)) as DoseState.Unmarked
        assertThat(u.until).isEqualTo(at(thursday.plusDays(1), 4))
        assertThat((state(daily, at(thursday.plusDays(1), 5)) as DoseState.Due).dose.date)
            .isEqualTo(thursday.plusDays(1))
    }

    @Test
    fun `F47_E2 a dose answered on the next day still answers its due date`() {
        val friday = at(thursday.plusDays(1), 10)
        val taken = state(weekly, friday, listOf(answer(weekly, thursday)))
        assertThat(taken).isInstanceOf(DoseState.Answered::class.java)
        assertThat(state(weekly, friday, listOf(answer(weekly, thursday, DoseStatus.SKIPPED))))
            .isEqualTo(DoseState.Answered(DoseSchedule.dueOn(weekly, thursday, zone, 4)!!, DoseStatus.SKIPPED))
    }

    @Test
    fun `A-2 any live row for the due date answers it, an unknown status (null) included`() {
        val s = state(weekly, at(thursday, 23), listOf(answer(weekly, thursday, status = null)))
        assertThat(s).isInstanceOf(DoseState.Answered::class.java)
        assertThat((s as DoseState.Answered).status).isNull()
    }

    @Test
    fun `A-2 a zone change after the answer never re-opens it`() {
        val answered = listOf(answer(weekly, thursday))
        val london = ZoneId.of("Europe/London")
        val now = at(thursday, 20, z = london) // 22:00 in Jerusalem, 20:00 in London
        val s = DoseSchedule.state(weekly, answered, now, london, 4, emptyList())
        assertThat(s).isInstanceOf(DoseState.Answered::class.java)
        assertThat(DoseSchedule.next(weekly, now, london, 4)!!.date).isEqualTo(thursday.plusWeeks(1))
    }

    @Test
    fun `A-2 a time edit on the same day keeps the answered dose answered`() {
        val marks = listOf(answer(daily, thursday))
        val later = daily.copy(timeMin = 9 * 60)
        assertThat(state(later, at(thursday, 8, 30), marks)).isInstanceOf(DoseState.Answered::class.java)
    }

    @Test
    fun `a weekday change mid-week - the new weekday is the next due, an answered old one stays answered`() {
        val tuesday = thursday.minusDays(2)
        val wasTuesday = weekly.copy(weekday = 2)
        val marks = listOf(answer(wasTuesday, tuesday))
        // He moved Tuesday to Thursday on Wednesday: Thursday is due, nothing asks about Tuesday again.
        assertThat((state(weekly, at(thursday, 9), marks) as DoseState.Due).dose.date).isEqualTo(thursday)
        // The previous Thursday came before his latest answer (Tuesday): never asked about.
        assertThat(state(weekly, at(thursday.minusDays(1), 12), marks)).isEqualTo(DoseState.None)
    }

    @Test
    fun `an ended medication has no state`() {
        assertThat(state(weekly.copy(endedDay = thursday), at(thursday, 19))).isEqualTo(DoseState.None)
    }

    @Test
    fun `A-10 a due inside an off range is never unmarked and never counted`() {
        val off = listOf(OffRange(at(thursday.minusDays(2), 12), at(thursday.plusDays(2), 12)))
        assertThat(state(weekly, at(thursday.plusDays(2), 13), off = off)).isEqualTo(DoseState.None)
        // Still off (open range): nothing at all.
        assertThat(state(weekly, at(thursday, 19), off = listOf(OffRange(at(thursday, 10), null))))
            .isEqualTo(DoseState.None)
    }

    @Test
    fun `before the medication started there is nothing to ask`() {
        val started = weekly.copy(startDay = thursday.plusDays(1))
        assertThat(state(started, at(thursday.plusDays(2), 12))).isEqualTo(DoseState.None)
    }

    // ---- sites -------------------------------------------------------------------------------------------------

    @Test
    fun `F47_G3 site rotation suggests the least recently used enabled site, never used first, fixed tie order`() {
        val week = 7 * 24 * h
        val now = at(thursday, 18)
        val history = listOf(
            SiteUse(InjectionSite.THIGH_R, now - 3 * week),
            SiteUse(InjectionSite.ABDOMEN_R, now - week),
            SiteUse(InjectionSite.ABDOMEN_L, now - 2 * week),
        )
        val enabled = InjectionSite.entries.toSet() - SitesOff.DEFAULT_OFF
        assertThat(SiteRotation.next(history, enabled)!!.site).isEqualTo(InjectionSite.THIGH_L)
        assertThat(SiteRotation.next(history, enabled)!!.lastUsed).isNull()
        val all = history + SiteUse(InjectionSite.THIGH_L, now - 4 * week)
        assertThat(SiteRotation.next(all, enabled)).isEqualTo(SiteSuggestion(InjectionSite.THIGH_L, now - 4 * week))
        assertThat(SiteRotation.next(emptyList(), enabled)!!.site).isEqualTo(InjectionSite.ABDOMEN_R)
    }

    @Test
    fun `A-12 a fresh medication never suggests an arm, all sites off but one suggests that one`() {
        val enabled = InjectionSite.entries.toSet() - SitesOff.DEFAULT_OFF
        repeat(10) { n ->
            val history = InjectionSite.entries.take(n % 4).map { SiteUse(it, n.toLong()) }
            assertThat(SiteRotation.next(history, enabled)!!.site).isNotIn(SitesOff.DEFAULT_OFF)
        }
        assertThat(SiteRotation.next(listOf(SiteUse(InjectionSite.ARM_L, 1)), setOf(InjectionSite.ARM_L))!!.site)
            .isEqualTo(InjectionSite.ARM_L)
        assertThat(SiteRotation.next(emptyList(), emptySet())).isNull()
    }

    // ---- the gate ----------------------------------------------------------------------------------------------

    @Test
    fun `F46_B1 the gate hides every entry point while the module is off and lists each once`() {
        ModuleEntry.entries.forEach { e ->
            assertThat(ModuleGate.visible(e, enabled = false)).isFalse()
            assertThat(ModuleGate.visible(e, enabled = true)).isTrue()
        }
        assertThat(ModuleEntry.entries.map { it.name }).containsNoDuplicates()
        // 016 T734d: TODAY_CARD (no Today card, T733TodayWithoutMedTest) and WALKING_IN_MODULE (the walking bar left
        // the module, screen-map) are gone with their surfaces.
        assertThat(ModuleEntry.entries.map { it.name }).containsNoneOf("TODAY_CARD", "WALKING_IN_MODULE")
        assertThat(ModuleEntry.entries.map { it.name }).containsAtLeast(
            "HUB_PLACE",
            "NOTIFICATIONS",
            "SUMMARY_OFFER",
            "PROTEIN_CHIPS",
            "PROTEIN_FIRST",
            "LOW_INTAKE_LINE",
            "FLUIDS_LINE",
        )
    }
}
