package app.kalil.core.today

import app.kalil.core.habits.FastState
import app.kalil.core.habits.WindowSpec
import app.kalil.core.model.MealSlot
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.Locale

/** T453 Today polish: DR-32 greeting + logging streak, DR-B02 NextAction sources, DR-28 Claude note, DR-30 numbers. */
class TodayPolishTest {
    private val breakfast = WindowSpec(MealSlot.BREAKFAST, 480, 570) // 08:00–09:30
    private val lunch = WindowSpec(MealSlot.LUNCH, 750, 840) // 12:30–14:00
    private val dinner = WindowSpec(MealSlot.DINNER, 1140, 1230) // 19:00–20:30
    private val windows = listOf(breakfast, lunch, dinner)
    private val all = setOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER)
    private val today = LocalDate.of(2026, 11, 9)

    private fun ago(vararg days: Long) = days.map { today.minusDays(it) }.toSet()

    @Test
    fun `DR32_greetingByHour`() {
        assertThat(Greeting.forHour(5)).isEqualTo(DayPart.MORNING)
        assertThat(Greeting.forHour(11)).isEqualTo(DayPart.MORNING)
        assertThat(Greeting.forHour(12)).isEqualTo(DayPart.AFTERNOON)
        assertThat(Greeting.forHour(16)).isEqualTo(DayPart.AFTERNOON)
        assertThat(Greeting.forHour(17)).isEqualTo(DayPart.EVENING)
        assertThat(Greeting.forHour(21)).isEqualTo(DayPart.EVENING)
        assertThat(Greeting.forHour(22)).isEqualTo(DayPart.NIGHT)
        assertThat(Greeting.forHour(0)).isEqualTo(DayPart.NIGHT)
        assertThat(Greeting.forHour(4)).isEqualTo(DayPart.NIGHT)
        // Out-of-range hours wrap (never crash on a bad clock).
        assertThat(Greeting.forHour(24 + 8)).isEqualTo(DayPart.MORNING)
        assertThat(Greeting.forHour(-1)).isEqualTo(DayPart.NIGHT)
    }

    @Test
    fun `DR32_loggingStreakCountsDaysTodayIsGrace`() {
        // Today not logged yet: the streak still stands (the day isn't over).
        assertThat(LoggingStreak.of(ago(1, 2, 3, 4, 5), today).days).isEqualTo(5)
        assertThat(LoggingStreak.of(ago(0, 1, 2, 3, 4, 5), today).days).isEqualTo(6)
        assertThat(LoggingStreak.of(emptySet(), today)).isEqualTo(Streak(0, freezeAvailable = false))
    }

    @Test
    fun `DR32_loggingStreakForgivesOneMissAWeek`() {
        // Logged today, -1, -2, missed -3, logged -4, -5: the missed day is bridged, not counted.
        val s = LoggingStreak.of(ago(0, 1, 2, 4, 5), today)
        assertThat(s.days).isEqualTo(5)
        assertThat(s.freezeAvailable).isFalse() // used this week
        // Two misses in a row end it.
        assertThat(LoggingStreak.of(ago(0, 3, 4), today).days).isEqualTo(1)
        // No miss in the last 7 days → the freeze is ready.
        assertThat(LoggingStreak.of(ago(0, 1, 2, 3, 4, 5, 6, 7, 8, 9), today).freezeAvailable).isTrue()
    }

    @Test
    fun `DR32_loggingStreakSecondMissInAWeekEndsIt`() {
        // Misses at -2 and -5 (same week) → the second one ends the streak.
        assertThat(LoggingStreak.of(ago(0, 1, 3, 4, 6), today).days).isEqualTo(4)
        // Misses 8 days apart: each week has its own freeze.
        assertThat(LoggingStreak.of(ago(0, 1, 3, 4, 5, 6, 7, 8, 9, 11, 12), today).days).isEqualTo(11)
    }

    @Test
    fun `DRB02_fastEventComesFirst`() {
        val soon = TodayRules.nextAction(
            windows,
            emptySet(),
            800,
            true,
            sources = NextSources(fast = FastState.Eating(20)),
        )
        assertThat(soon).isEqualTo(NextAction.FastClosesSoon(20, cutOff = false))
        val cut = TodayRules.nextAction(
            windows,
            emptySet(),
            800,
            true,
            sources = NextSources(fast = FastState.Open(30)),
        )
        assertThat(cut).isEqualTo(NextAction.FastClosesSoon(30, cutOff = true))
        // Far from closing → the meal window wins.
        val far = TodayRules.nextAction(
            windows,
            emptySet(),
            800,
            true,
            sources = NextSources(fast = FastState.Eating(120)),
        )
        assertThat(far).isEqualTo(NextAction.SnapMeal(MealSlot.LUNCH))
    }

    @Test
    fun `DRB02_waterBehindPaceAfterMeals`() {
        // 15:00, all meals logged; the day runs 08:00–20:30 → 56 % of 2,500 = 1,400 expected.
        val behind = TodayRules.nextAction(windows, all, 900, true, sources = NextSources(500, 2500))
        assertThat(behind).isEqualTo(NextAction.DrinkWater(500, 2500))
        // Within two cups of the pace → nothing to ask.
        val close = TodayRules.nextAction(windows, all, 900, true, sources = NextSources(1000, 2500))
        assertThat(close).isEqualTo(NextAction.None)
        // An open meal window still comes before water.
        val meal = TodayRules.nextAction(windows, emptySet(), 800, true, sources = NextSources(0, 2500))
        assertThat(meal).isEqualTo(NextAction.SnapMeal(MealSlot.LUNCH))
    }

    @Test
    fun `DRB02_waterPaceRule`() {
        assertThat(TodayRules.waterBehindPace(0, 2500, nowMin = 480, dayStartMin = 480, dayEndMin = 1230)).isFalse()
        assertThat(TodayRules.waterBehindPace(0, 2500, nowMin = 700, dayStartMin = 480, dayEndMin = 1230)).isTrue()
        assertThat(TodayRules.waterBehindPace(2500, 2500, nowMin = 1200, dayStartMin = 480, dayEndMin = 1230)).isFalse()
        assertThat(TodayRules.waterBehindPace(0, 0, nowMin = 1200, dayStartMin = 480, dayEndMin = 1230)).isFalse()
        // After the day's end the full goal is expected; before its start nothing is.
        assertThat(TodayRules.waterBehindPace(1900, 2500, nowMin = 1300, dayStartMin = 480, dayEndMin = 1230)).isTrue()
        assertThat(TodayRules.waterBehindPace(0, 2500, nowMin = 300, dayStartMin = 480, dayEndMin = 1230)).isFalse()
    }

    @Test
    fun `DRB02_claudeNudgeIsTheLastSource`() {
        val nudge = NoteRef("m1", MessageType.NUDGE, MessageState.NEW, deliverAt = 1, expiresAt = null, title = "Walk?")
        val a = TodayRules.nextAction(windows, all, 900, true, sources = NextSources(note = nudge))
        assertThat(a).isEqualTo(NextAction.ClaudeNudge("m1", "Walk?"))
        // Only a NUDGE asks; an insight stays in the spotlight.
        val insight = nudge.copy(type = MessageType.INSIGHT)
        assertThat(TodayRules.nextAction(windows, all, 900, true, sources = NextSources(note = insight)))
            .isEqualTo(NextAction.None)
        // Water behind pace comes before the nudge.
        val both = TodayRules.nextAction(windows, all, 900, true, sources = NextSources(0, 2500, note = nudge))
        assertThat(both).isEqualTo(NextAction.DrinkWater(0, 2500))
        // A life mode keeps the card calm (FR-D09).
        val calm = TodayRules.nextAction(
            windows,
            all,
            900,
            true,
            mealNudges = false,
            sources = NextSources(note = nudge),
        )
        assertThat(calm).isEqualTo(NextAction.None)
    }

    @Test
    fun `DR28_latestUnreadNote`() {
        val old =
            NoteRef("a", MessageType.INSIGHT, MessageState.NOTIFIED, deliverAt = 100, expiresAt = null, title = "A")
        val read = NoteRef("b", MessageType.NUDGE, MessageState.READ, deliverAt = 200, expiresAt = null, title = "B")
        val future = NoteRef("c", MessageType.NUDGE, MessageState.NEW, deliverAt = 900, expiresAt = null, title = "C")
        val expired = NoteRef("d", MessageType.NUDGE, MessageState.NEW, deliverAt = 150, expiresAt = 300, title = "D")
        val fresh = NoteRef("e", MessageType.SUMMARY, MessageState.NEW, deliverAt = 120, expiresAt = 1000, title = "E")
        assertThat(TodayRules.latestUnread(listOf(old, read, future, expired, fresh), nowMillis = 500)?.id)
            .isEqualTo("e")
        assertThat(TodayRules.latestUnread(listOf(read, future), nowMillis = 500)).isNull()
    }

    @Test
    fun `DR30_compactNumbers`() {
        val en = Locale.ENGLISH
        val he = Locale.forLanguageTag("he")
        assertThat(CompactNumber.format(950, en)).isEqualTo("950")
        assertThat(CompactNumber.format(8000, en)).isEqualTo("8k")
        assertThat(CompactNumber.format(8000, he)).isEqualTo("8 אלף")
        assertThat(CompactNumber.format(8000, Locale.forLanguageTag("iw"))).isEqualTo("8 אלף")
        // One decimal under 10k, truncated (never shows more than he did).
        assertThat(CompactNumber.format(8490, en)).isEqualTo("8.4k")
        assertThat(CompactNumber.format(8990, he)).isEqualTo("8.9 אלף")
        assertThat(CompactNumber.format(12_600, en)).isEqualTo("12k")
        assertThat(CompactNumber.format(1_250_000, en)).isEqualTo("1.2M")
        assertThat(CompactNumber.format(1_250_000, he)).isEqualTo("1.2 מיליון")
        assertThat(CompactNumber.format(-8000, en)).isEqualTo("-8k")
        // The decimal separator follows the locale.
        assertThat(CompactNumber.format(8400, Locale.GERMAN)).isEqualTo("8,4k")
    }
}
