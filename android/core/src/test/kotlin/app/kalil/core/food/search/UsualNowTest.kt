package app.kalil.core.food.search

import app.kalil.core.food.bank.BankFixture
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** 006 T502 (FR-B05, A-3, A-8, A-9, Q-2): "עכשיו בדרך כלל" — what he usually eats around now. */
class UsualNowTest {
    private val offset = 120 // Israel winter, minutes east of UTC
    private val today = LocalDate.parse("2026-11-30")
    private val bank = BankFixture.foods

    private fun at(day: LocalDate, time: String): Long =
        day.atTime(LocalTime.parse(time)).toInstant(ZoneOffset.ofTotalSeconds(offset * 60)).toEpochMilli()

    private var n = 0

    private fun log(
        food: String,
        daysAgo: Long,
        time: String,
        slot: MealSlot,
        entry: String = "e${n++}",
        copiedFrom: Pair<Long, String>? = null,
        planned: Boolean = false,
        backfilled: Boolean = false,
        logLater: Boolean = false,
    ): UsualLog {
        val d = today.minusDays(daysAgo)
        val eaten = at(d, time)
        val created = when {
            planned -> eaten - 3 * 3_600_000L
            logLater -> eaten + 2 * 3_600_000L
            else -> eaten + 60_000L
        }
        return UsualLog(
            foodId = food,
            entryId = entry,
            logicalDay = d.toString(),
            slot = slot,
            loggedAt = eaten,
            tzOffsetMin = offset,
            createdAt = created,
            copiedFromId = copiedFrom?.let { "src" },
            sourceLoggedAt = copiedFrom?.let { (ago, t) -> at(today.minusDays(ago), t) },
            sourceTzOffsetMin = copiedFrom?.let { offset },
            backfilled = backfilled,
        )
    }

    private fun pick(
        logs: List<UsualLog>,
        time: String,
        slot: MealSlot,
        loggingDays: Int = 21,
        dismissed: Set<String> = emptySet(),
        excludedDays: Set<String> = emptySet(),
        bankOwned: Set<String> = emptySet(),
        limit: Int = UsualNow.SHOWN,
    ) = UsualNow.pick(
        logs,
        UsualNow.Now(at(today, time), offset, slot),
        loggingDays = loggingDays,
        excludedDays = excludedDays,
        dismissed = dismissed,
        bank = bank,
        bankOwned = bankOwned,
        limit = limit,
    )

    private fun foods(picks: List<UsualPick>) = picks.filterIsInstance<UsualPick.Food>().map { it.foodId }

    /** Three weeks: oats + coffee at 08:00, rice + chicken at 13:00, an apple at 16:30 most days. */
    private val threeWeeks: List<UsualLog> = (1L..21L).flatMap { d ->
        listOf(
            log("oats", d, "08:00", MealSlot.BREAKFAST, "b$d"),
            log("coffee", d, "08:10", MealSlot.BREAKFAST, "b$d"),
            log("rice", d, "13:00", MealSlot.LUNCH, "l$d"),
            log("chicken", d, "13:05", MealSlot.LUNCH, "l$d"),
        ) + if (d % 3 != 0L) listOf(log("apple", d, "16:30", MealSlot.SNACK)) else emptyList()
    }

    @Test
    fun `F35_G1 three weeks of history - breakfast foods at 08-00, lunch foods at 13-00 (SC-B2)`() {
        val morning = foods(pick(threeWeeks, "08:00", MealSlot.BREAKFAST))
        assertThat(morning.take(2)).containsExactly("oats", "coffee")
        assertThat(morning).containsNoneOf("rice", "chicken")
        val noon = foods(pick(threeWeeks, "13:00", MealSlot.LUNCH))
        assertThat(noon.take(2)).containsExactly("rice", "chicken")
        assertThat(noon).containsNoneOf("oats", "coffee")
        // with 3 weeks of history there is no cold-start fill
        assertThat(pick(threeWeeks, "08:00", MealSlot.BREAKFAST).filterIsInstance<UsualPick.Bank>()).isEmpty()
    }

    @Test
    fun `T502 closeness - 1 within 90 min, 0 from 180 min, 0_5 for the same slot (A-9)`() {
        val eatenAt = at(today, "08:00")
        assertThat(
            UsualNow.closeness(
                eatenAt,
                offset,
                MealSlot.SNACK,
                UsualNow.Now(at(today, "09:30"), offset, MealSlot.LUNCH),
            ),
        )
            .isWithin(1e-9).of(1.0)
        assertThat(
            UsualNow.closeness(
                eatenAt,
                offset,
                MealSlot.SNACK,
                UsualNow.Now(at(today, "10:15"), offset, MealSlot.LUNCH),
            ),
        )
            .isWithin(1e-9).of(0.5)
        assertThat(
            UsualNow.closeness(
                eatenAt,
                offset,
                MealSlot.SNACK,
                UsualNow.Now(at(today, "11:00"), offset, MealSlot.LUNCH),
            ),
        )
            .isWithin(1e-9).of(0.0)
        assertThat(
            UsualNow.closeness(
                eatenAt,
                offset,
                MealSlot.LUNCH,
                UsualNow.Now(at(today, "13:00"), offset, MealSlot.LUNCH),
            ),
        )
            .isWithin(1e-9).of(0.5)
        // across midnight: 23:30 is 60 min from 00:30
        assertThat(
            UsualNow.closeness(
                at(today, "23:30"),
                offset,
                MealSlot.SNACK,
                UsualNow.Now(at(today.plusDays(1), "00:30"), offset, MealSlot.DINNER),
            ),
        ).isWithin(1e-9).of(1.0)
    }

    @Test
    fun `F35_M1 copies count at their source's hour, planned and back-filled for frequency only (A-8)`() {
        // a copy made at 20:00 of a breakfast eaten at 08:00 still teaches 08:00
        val copy = log("yogurt", 1, "20:00", MealSlot.BREAKFAST, copiedFrom = 2L to "08:00")
        assertThat(foods(pick(listOf(copy), "08:00", MealSlot.BREAKFAST))).containsExactly("yogurt")
        assertThat(foods(pick(listOf(copy), "20:00", MealSlot.DINNER))).isEmpty()
        // planned at 08:00 for 13:00 lunch: only the slot counts (0.5), never the clock
        val planned = log("salad", 1, "13:00", MealSlot.LUNCH, planned = true)
        val score = UsualNow.scores(listOf(planned), UsualNow.Now(at(today, "13:00"), offset, MealSlot.LUNCH))
        assertThat(score.getValue("salad")).isWithin(1e-3).of(0.5 * UsualNow.recency(1.0))
        assertThat(
            UsualNow.scores(listOf(planned), UsualNow.Now(at(today, "13:00"), offset, MealSlot.DINNER)),
        ).isEmpty()
        val backfilled = log("soup", 1, "12:00", MealSlot.LUNCH, backfilled = true)
        val later = log("pie", 1, "12:00", MealSlot.LUNCH, logLater = true)
        val s2 = UsualNow.scores(listOf(backfilled, later), UsualNow.Now(at(today, "12:00"), offset, MealSlot.LUNCH))
        assertThat(s2.getValue("soup")).isLessThan(0.51)
        assertThat(s2.getValue("pie")).isLessThan(0.51)
    }

    @Test
    fun `F35_E1 a single log 59 days ago is below 0_25, so not shown (A-9)`() {
        val old = log("cake", 59, "08:00", MealSlot.BREAKFAST)
        assertThat(foods(pick(listOf(old), "08:00", MealSlot.BREAKFAST))).isEmpty()
        val older = log("cake", 61, "08:00", MealSlot.BREAKFAST)
        assertThat(
            UsualNow.scores(listOf(older), UsualNow.Now(at(today, "08:00"), offset, MealSlot.BREAKFAST)),
        ).isEmpty()
        val recent = log("cake", 3, "08:00", MealSlot.BREAKFAST)
        assertThat(foods(pick(listOf(recent), "08:00", MealSlot.BREAKFAST))).containsExactly("cake")
    }

    @Test
    fun `F35_E2 a saved meal of 4 items counts as one food, one hit per entry (A-3)`() {
        val meal = (1..4).map { log("meal", 1, "13:00", MealSlot.LUNCH, entry = "m1") }
        val one = log("meal", 1, "13:00", MealSlot.LUNCH, entry = "m2")
        val s = UsualNow.scores(meal, UsualNow.Now(at(today, "13:00"), offset, MealSlot.LUNCH))
        val s1 = UsualNow.scores(listOf(one), UsualNow.Now(at(today, "13:00"), offset, MealSlot.LUNCH))
        assertThat(s.getValue("meal")).isWithin(1e-9).of(s1.getValue("meal"))
    }

    @Test
    fun `T502 Sick or Break days are not counted, dismissed foods are not shown, top 6 only`() {
        val sick = log("soup", 1, "13:00", MealSlot.LUNCH)
        assertThat(foods(pick(listOf(sick), "13:00", MealSlot.LUNCH, excludedDays = setOf(sick.logicalDay)))).isEmpty()
        assertThat(foods(pick(threeWeeks, "08:00", MealSlot.BREAKFAST, dismissed = setOf("oats"))))
            .doesNotContain("oats")
        val many = (1..9).flatMap { f -> (1L..3L).map { d -> log("f$f", d, "08:00", MealSlot.BREAKFAST) } }
        assertThat(pick(many, "08:00", MealSlot.BREAKFAST)).hasSize(6)
        assertThat(pick(many, "08:00", MealSlot.BREAKFAST, limit = 5)).hasSize(5)
    }

    @Test
    fun `F35_U1 fresh install - bank basics for the meal fill the places, in the curated order (Q-2)`() {
        val fresh = pick(emptyList(), "08:00", MealSlot.BREAKFAST, loggingDays = 0)
        assertThat(fresh).hasSize(6)
        val ids = fresh.map { (it as UsualPick.Bank).food.id }
        assertThat(ids.first()).isEqualTo(bank.first { it.coldRank(MealSlot.BREAKFAST) == 1 }.id)
        assertThat(ids).isEqualTo(
            bank.filter { it.coldRank(MealSlot.BREAKFAST) != null }.sortedBy { it.coldRank(MealSlot.BREAKFAST) }
                .take(6).map { it.id },
        )
        // his own foods first, the bank fills only the empty places; dismissed and owned bank foods are skipped
        val mine = log("toast", 1, "08:00", MealSlot.BREAKFAST)
        val first = ids.first()
        val mixed = pick(listOf(mine), "08:00", MealSlot.BREAKFAST, loggingDays = 1, dismissed = setOf(first))
        assertThat(mixed.first()).isEqualTo(UsualPick.Food("toast", mixed.first().let { (it as UsualPick.Food).score }))
        assertThat(mixed.filterIsInstance<UsualPick.Bank>().map { it.food.id }).doesNotContain(first)
        assertThat(mixed).hasSize(6)
        val owned = pick(emptyList(), "08:00", MealSlot.BREAKFAST, loggingDays = 0, bankOwned = setOf(first))
        assertThat(owned.map { (it as UsualPick.Bank).food.id }).doesNotContain(first)
        // from 7 logging days on, no fill
        assertThat(pick(listOf(mine), "08:00", MealSlot.BREAKFAST, loggingDays = 7)).hasSize(1)
    }
}
