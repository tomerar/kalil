package app.kalil.core.reminders

import app.kalil.core.model.MealSlot
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.reminders.SmartReminders.MealAction
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** T418 (US-L9, G14, FR-L12, DR-B10, G25): the pure rules behind the smart reminders. */
class SmartRemindersTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val day = LocalDate.of(2026, 11, 9)

    // Quiet 22:30–07:00 → awake 07:00–23:00 (DaySetup), 2400 ml → 150 ml an hour, one cup (250) = 100 min.
    private val quiet = DaySetup.quietHours(7 * 60, 23 * 60)

    private fun at(h: Int, m: Int = 0, d: LocalDate = day, z: ZoneId = zone): Long =
        ZonedDateTime.of(d, LocalTime.of(h, m), z).toInstant().toEpochMilli()

    private fun water(
        drank: Int,
        nudges: List<Long> = emptyList(),
        muted: LocalDate? = null,
        intensity: NotificationIntensity = NotificationIntensity.INTENSE,
        q: QuietHours = quiet,
    ) = WaterPaceState(2400, drank, q, nudges = nudges, mutedDay = muted, intensity = intensity)

    @Test
    fun `T418 G14 wake and sleep come from the quiet hours of Day setup`() {
        assertThat(SmartReminders.awake(quiet)).isEqualTo(7 * 60 to 23 * 60)
        assertThat(SmartReminders.awake(QuietHours(23 * 60 + 30, 6 * 60))).isEqualTo(6 * 60 to 0)
    }

    @Test
    fun `T418 G14 behind on fluid by 15-00 - one nudge, none when on pace`() {
        // Expected at 15:00 = 1200 ml. 900 ml drunk: behind since 900 + 250 = 1150 ml → 14:40.
        val behind = water(900)
        assertThat(SmartReminders.nextWaterNudge(behind, at(15), zone)).isEqualTo(at(15))
        assertThat(SmartReminders.waterNudgeNow(behind, at(15), zone)).isTrue()
        // After that one nudge: the next is 90 min later at the earliest, never a second one now.
        val nudged = water(900, nudges = listOf(at(15)))
        assertThat(SmartReminders.waterNudgeNow(nudged, at(15, 1), zone)).isFalse()
        assertThat(SmartReminders.nextWaterNudge(nudged, at(15, 1), zone)).isEqualTo(at(16, 30))
        // On pace (1200 ml at 15:00): no nudge now; the next only once he falls a cup behind (1450 ml → 16:40).
        val onPace = water(1200)
        assertThat(SmartReminders.waterNudgeNow(onPace, at(15), zone)).isFalse()
        assertThat(SmartReminders.nextWaterNudge(onPace, at(15), zone)).isEqualTo(at(16, 40))
    }

    @Test
    fun `T418 G14 no nudge in the 30 minutes after he logged a drink, even while still behind`() {
        val justDrank = water(900).copy(lastDrinkAt = at(14, 50))
        assertThat(SmartReminders.waterNudgeNow(justDrank, at(15), zone)).isFalse()
        assertThat(SmartReminders.nextWaterNudge(justDrank, at(15), zone)).isEqualTo(at(15, 20))
        assertThat(SmartReminders.behindNow(justDrank, at(15), zone)).isTrue() // his own "Later" still comes
    }

    @Test
    fun `T418 G14 his Later comes back inside the spacing while he is still behind, never when muted`() {
        val nudged = water(900, nudges = listOf(at(15)))
        assertThat(SmartReminders.behindNow(nudged, at(15, 30), zone)).isTrue() // a cup behind, 30 min later
        assertThat(SmartReminders.behindNow(water(1300, nudges = listOf(at(15))), at(15, 30), zone)).isFalse()
        assertThat(SmartReminders.behindNow(water(900, muted = day), at(15, 30), zone)).isFalse()
    }

    @Test
    fun `T418 G14 a day that is done arms tomorrow's first nudge - no polling, the alarm is at wake pace`() {
        // Goal met at 21:00: nothing more today; tomorrow 07:00 + 100 min (one cup of 2400 over 16 h).
        val done = water(2400)
        assertThat(SmartReminders.nextWaterNudge(done, at(21), zone)).isEqualTo(at(8, 40, day.plusDays(1)))
        // After the last 60 min before sleep he is never nudged tonight either.
        assertThat(SmartReminders.waterNudgeNow(water(0), at(22, 10), zone)).isFalse()
    }

    @Test
    fun `T418 G14 quiet hours - a nudge due in them waits for their end`() {
        // Quiet 21:30–09:00 → awake 09:00–22:00, 2400 ml over 13 h: nothing before wake-up, however far behind.
        val late = QuietHours(21 * 60 + 30, 9 * 60)
        val s = water(0, q = late)
        // One cup behind at 09:00 + 81.25 min = 10:21:15; before then nothing (and never inside 21:30–09:00).
        val next = SmartReminders.nextWaterNudge(s, at(8), zone)!!
        assertThat(next).isEqualTo(at(10, 21) + 15_000L)
        assertThat(SmartReminders.waterNudgeNow(s, at(8, 30), zone)).isFalse()
    }

    @Test
    fun `T418 G14 mute today ends at the logical day - not at midnight`() {
        val dayStart = 4
        val muted = water(0, muted = day)
        assertThat(SmartReminders.isMuted(day, at(23, 59), zone, dayStart)).isTrue()
        assertThat(SmartReminders.isMuted(day, at(3, 59, day.plusDays(1)), zone, dayStart)).isTrue() // still "today"
        assertThat(SmartReminders.isMuted(day, at(4, 0, day.plusDays(1)), zone, dayStart)).isFalse()
        assertThat(SmartReminders.muteEnd(at(13), zone, dayStart)).isEqualTo(at(4, 0, day.plusDays(1)))
        // Muted, far behind: nothing today; tomorrow's first nudge.
        assertThat(SmartReminders.waterNudgeNow(muted, at(13), zone, dayStart)).isFalse()
        assertThat(SmartReminders.nextWaterNudge(muted, at(13), zone, dayStart)).isEqualTo(at(8, 40, day.plusDays(1)))
    }

    @Test
    fun `T418 F28 mute today on a DST fall-back night still ends at the day start`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val night = LocalDate.of(2026, 10, 24) // clocks go back 03:00 → 02:00 on Oct 25
        val end = SmartReminders.muteEnd(at(20, 0, night, berlin), berlin, 4)
        assertThat(end).isEqualTo(at(4, 0, night.plusDays(1), berlin))
        assertThat(end - at(20, 0, night, berlin)).isEqualTo(9 * 3_600_000L) // 8 h on the clock, 9 real
    }

    @Test
    fun `T418 F28 DST spring-forward - the nudge time is real elapsed pace, the alarm lands once`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val spring = LocalDate.of(2026, 3, 29) // 02:00 → 03:00; the awake day 07:00–23:00 is a normal 16 h
        val s = water(0)
        val next = SmartReminders.nextWaterNudge(s, at(5, 0, spring, berlin), berlin)
        assertThat(next).isEqualTo(at(8, 40, spring, berlin))
    }

    @Test
    fun `T418 DR-02 calm and normal space the nudges out`() {
        val last = listOf(at(12))
        val intense = water(0, nudges = last)
        val calm = water(0, nudges = last, intensity = NotificationIntensity.CALM)
        val normal = water(0, nudges = last, intensity = NotificationIntensity.NORMAL)
        assertThat(SmartReminders.nextWaterNudge(intense, at(12, 1), zone)).isEqualTo(at(13, 30))
        assertThat(SmartReminders.nextWaterNudge(normal, at(12, 1), zone)).isEqualTo(at(14, 15))
        assertThat(SmartReminders.nextWaterNudge(calm, at(12, 1), zone)).isEqualTo(at(16, 30))
    }

    @Test
    fun `T418 G14 only today's nudges count toward the 6 a day`() {
        val yesterday = List(6) { at(9 + it * 2, 0, day.minusDays(1)) }
        assertThat(SmartReminders.waterNudgeNow(water(0, nudges = yesterday), at(15), zone)).isTrue()
        val today = List(6) { at(7 + it, 30) }
        assertThat(SmartReminders.waterNudgeNow(water(0, nudges = today), at(15), zone)).isFalse()
    }

    @Test
    fun `F27_G3 T418 DR-B10 G25 meal actions - at most three, Later always, Snap only with Claude`() {
        assertThat(SmartReminders.mealActions(yesterday = true, favorite = true, claude = true))
            .containsExactly(MealAction.SAME_AS_YESTERDAY, MealAction.SNAP_IN_CLAUDE, MealAction.LATER).inOrder()
        assertThat(SmartReminders.mealActions(yesterday = false, favorite = true, claude = true))
            .containsExactly(MealAction.LOG_FAVORITE, MealAction.SNAP_IN_CLAUDE, MealAction.LATER).inOrder()
        // G25: no Claude app → no Snap; the free place goes to the favorite, else to "mute today".
        assertThat(SmartReminders.mealActions(yesterday = true, favorite = true, claude = false))
            .containsExactly(MealAction.SAME_AS_YESTERDAY, MealAction.LOG_FAVORITE, MealAction.LATER).inOrder()
        assertThat(SmartReminders.mealActions(yesterday = true, favorite = false, claude = false))
            .containsExactly(MealAction.SAME_AS_YESTERDAY, MealAction.LATER, MealAction.MUTE_TODAY).inOrder()
        assertThat(SmartReminders.mealActions(yesterday = false, favorite = false, claude = false))
            .containsExactly(MealAction.LATER, MealAction.MUTE_TODAY).inOrder()
        assertThat(SmartReminders.mealActions(yesterday = false, favorite = false, claude = true))
            .containsExactly(MealAction.SNAP_IN_CLAUDE, MealAction.LATER, MealAction.MUTE_TODAY).inOrder()
    }

    @Test
    fun `T418 DR-B10 the favorite for a meal is the one he logs most in it, else his first favorite`() {
        val favorites = listOf("yogurt", "salad", "toast")
        val used = listOf(
            MealSlot.LUNCH to "salad",
            MealSlot.LUNCH to "salad",
            MealSlot.LUNCH to "toast",
            MealSlot.BREAKFAST to "toast",
            MealSlot.LUNCH to "pizza", // not a favorite
            MealSlot.LUNCH to "pizza",
            MealSlot.LUNCH to "pizza",
        )
        assertThat(SmartReminders.favoriteFor(MealSlot.LUNCH, favorites, used)).isEqualTo("salad")
        assertThat(SmartReminders.favoriteFor(MealSlot.BREAKFAST, favorites, used)).isEqualTo("toast")
        assertThat(SmartReminders.favoriteFor(MealSlot.DINNER, favorites, used)).isEqualTo("yogurt")
        assertThat(SmartReminders.favoriteFor(MealSlot.DINNER, emptyList(), used)).isNull()
    }

    @Test
    fun `T418 G14 move it - the first suggestion by window start, none on another day than today`() {
        val windows =
            listOf(MealWindow(MealSlot.DINNER, 19 * 60, 21 * 60), MealWindow(MealSlot.LUNCH, 12 * 60, 14 * 60))
        val suggestions = windows.map { w -> MoveSuggestion(w.slot, w.startMin + 60, w, w.copy(startMin = 0), 7) }
        assertThat(SmartReminders.firstSuggestion(suggestions)?.slot).isEqualTo(MealSlot.LUNCH)
        assertThat(SmartReminders.firstSuggestion(emptyList())).isNull()
    }
}
