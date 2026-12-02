package app.kalil.core.day

import app.kalil.core.food.search.UsualPick
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.CloseDayMark
import app.kalil.core.notify.GateDecision
import app.kalil.core.notify.GateSettings
import app.kalil.core.notify.GateState
import app.kalil.core.notify.NotificationGate
import app.kalil.core.notify.NotificationKind
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** T545 (FR-E01, FR-E07, FR-E10, FR-E11, A-2, A-6): the close-day rules, with a fake clock. */
class CloseDayTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val quiet = QuietHours(22 * 60 + 30, 7 * 60)
    private val windows = DefaultSchedule.mealWindows
    private val day = LocalDate.of(2026, 12, 2) // a Wednesday
    private val h = 60

    private fun at(d: LocalDate, hh: Int, mm: Int = 0) =
        LocalDateTime.of(d, java.time.LocalTime.of(hh, mm)).atZone(zone).toInstant().toEpochMilli()

    private fun mealFires() = windows.map { w ->
        ReminderRules.next(
            ReminderSchedule.Meals(listOf(app.kalil.core.reminders.MealWindow(w.slot, w.startMin, w.endMin))),
            w.startMin,
            quiet,
        )!!
    }

    @Test
    fun `F41_M1 defaults - close-day rings at 21_00 and absorbs only the dinner reminder`() {
        val ring = CloseDay.fireMinute(CloseDay.DEFAULT_MIN, quiet)
        assertThat(ring).isEqualTo(21 * h)
        val absorbed = mealFires().filter { f ->
            CloseDay.absorbs(f.minute, windows.first { it.slot == f.slot }.startMin, ring)
        }.map { it.slot }
        assertThat(absorbed).containsExactly(MealSlot.DINNER) // its reminder is at 21:15
    }

    @Test
    fun `F41_M2 close-day off - the dinner reminder is back`() {
        val dinner = windows.first { it.slot == MealSlot.DINNER }
        assertThat(CloseDay.absorbs(21 * h + 15, dinner.startMin, null)).isFalse()
    }

    @Test
    fun `A-6 close-day at 18_00 keeps the dinner reminder, a 21_30 dinner window keeps its reminder`() {
        assertThat(CloseDay.absorbs(21 * h + 15, 19 * h, 18 * h)).isFalse()
        assertThat(CloseDay.absorbs(23 * h + 15, 21 * h + 30, 21 * h)).isFalse()
        // Within the hour before and the window started: absorbed.
        assertThat(CloseDay.absorbs(20 * h, 19 * h, 21 * h)).isTrue()
        assertThat(CloseDay.absorbs(19 * h + 59, 19 * h, 21 * h)).isFalse()
    }

    @Test
    fun `F41_E1 quiet hours from 20_30 - close-day at 20_00 absorbs only meals started by 20_00`() {
        val early = QuietHours(20 * h + 30, 7 * h)
        val ring = CloseDay.fireMinute(21 * h, early)
        assertThat(ring).isEqualTo(20 * h)
        assertThat(CloseDay.absorbs(19 * h + 30, 19 * h, ring)).isTrue()
        assertThat(CloseDay.absorbs(19 * h + 30, 20 * h + 15, ring)).isFalse()
        // Outside quiet hours the setting stands; across midnight too.
        assertThat(CloseDay.fireMinute(19 * h, early)).isEqualTo(19 * h)
        assertThat(CloseDay.fireMinute(2 * h, quiet)).isEqualTo(22 * h)
    }

    @Test
    fun `F41_E2 nothing open and no photos - no notification, and none once the day has a state`() {
        assertThat(CloseDay.notification(emptyList(), 0, hasState = false, known = null)).isNull()
        assertThat(CloseDay.notification(listOf(MealSlot.DINNER), 1, hasState = true, known = null)).isNull()
    }

    @Test
    fun `F41_G1 exactly one open meal and no photos - known meal, about regular, didn't eat`() {
        val n = CloseDay.notification(listOf(MealSlot.DINNER), 0, hasState = false, known = KnownMeal.Yesterday(520))!!
        assertThat(n.open).containsExactly(MealSlot.DINNER)
        assertThat(n.actions).containsExactly(
            CloseDayAction.KNOWN,
            CloseDayAction.ESTIMATE_REGULAR,
            CloseDayAction.SKIP_ONE,
        ).inOrder()
        val noKnown = CloseDay.notification(listOf(MealSlot.DINNER), 0, hasState = false, known = null)!!
        assertThat(noKnown.actions).containsExactly(CloseDayAction.ESTIMATE_REGULAR, CloseDayAction.SKIP_ONE).inOrder()
    }

    @Test
    fun `F41_G2 more open or a photo - close the day, didn't eat more, later`() {
        val n = CloseDay.notification(listOf(MealSlot.LUNCH, MealSlot.DINNER), 1, hasState = false, known = null)!!
        assertThat(n.photos).isEqualTo(1)
        assertThat(n.actions).containsExactly(CloseDayAction.OPEN_SHEET, CloseDayAction.SKIP_ALL, CloseDayAction.LATER)
            .inOrder()
        val photoOnly = CloseDay.notification(emptyList(), 2, hasState = false, known = null)!!
        assertThat(photoOnly.actions.first()).isEqualTo(CloseDayAction.OPEN_SHEET)
    }

    @Test
    fun `F41_B6 R5 only photos waiting - no Didn't eat more (nothing to skip), the sheet and Later stay`() {
        val photoOnly = CloseDay.notification(emptyList(), 2, hasState = false, known = null)!!
        assertThat(photoOnly.actions).containsExactly(CloseDayAction.OPEN_SHEET, CloseDayAction.LATER).inOrder()
    }

    private val bank = app.kalil.core.food.bank.BankFood(
        id = "b1",
        nameHe = "לחם",
        nameEn = "Bread",
        group = "g",
        kcal = 250.0,
        proteinG = 8.0,
        carbsG = 48.0,
        fatG = 2.0,
        portions = emptyList(),
        source = "moh:1",
        sourceDate = "2025",
    )

    @Test
    fun `F41_B1 the known meal - yesterday's non-estimate first, else his own usual, never a bank basic`() {
        fun y(kcal: Int, source: FoodSource = FoodSource.MANUAL, status: AiStatus = AiStatus.NONE) =
            YesterdayEntry(kcal, source, status)
        val usual = listOf(UsualPick.Food("omelette", 3.0))
        assertThat(CloseDay.knownMeal(listOf(y(300), y(220)), usual)).isEqualTo(KnownMeal.Yesterday(520))
        // An estimate-only yesterday or a pending photo offers no "like yesterday".
        assertThat(
            CloseDay.knownMeal(listOf(y(640, FoodSource.ESTIMATE)), usual),
        ).isEqualTo(KnownMeal.Usual("omelette"))
        assertThat(CloseDay.knownMeal(listOf(y(0, FoodSource.PHOTO, AiStatus.PENDING)), emptyList())).isNull()
        // Estimates are left out of the sum; the rest counts.
        assertThat(
            CloseDay.knownMeal(listOf(y(300), y(640, FoodSource.ESTIMATE)), usual),
        ).isEqualTo(KnownMeal.Yesterday(300))
        val bankFirst = listOf(UsualPick.Bank(bank), UsualPick.Food("salad", 1.0))
        assertThat(CloseDay.knownMeal(emptyList(), bankFirst)).isEqualTo(KnownMeal.Usual("salad"))
        assertThat(CloseDay.knownMeal(emptyList(), listOf(UsualPick.Bank(bank))))
            .isNull()
    }

    @Test
    fun `A-2 an evening answer is placed in the middle of the window, never after now`() {
        val lunch = windows.first { it.slot == MealSlot.LUNCH }
        assertThat(CloseDay.eatenAtMinute(lunch, nowMin = 21 * h)).isEqualTo(13 * h + 15)
        assertThat(CloseDay.eatenAtMinute(lunch, nowMin = 13 * h)).isEqualTo(13 * h)
        val late = app.kalil.core.habits.WindowSpec(MealSlot.DINNER, 23 * h, 1 * h)
        assertThat(CloseDay.eatenAtMinute(late, nowMin = null)).isEqualTo(24 * h)
    }

    @Test
    fun `CLOSE_DAY kind - dropped in Sick and Break and in quiet hours, posted in Travel`() {
        val nine = at(day, 21)

        fun decide(mode: LifeMode, now: Long = nine) =
            NotificationGate.decide(NotificationKind.CLOSE_DAY, now, zone, GateSettings(quiet, lifeMode = mode))
        assertThat(decide(LifeMode.SICK)).isEqualTo(GateDecision.Drop)
        assertThat(decide(LifeMode.BREAK)).isEqualTo(GateDecision.Drop)
        assertThat(decide(LifeMode.TRAVEL)).isEqualTo(GateDecision.Post(silent = false))
        assertThat(decide(LifeMode.NORMAL, at(day, 23))).isEqualTo(GateDecision.Drop)
        assertThat(AlarmChannel.CLOSE_DAY.kind).isEqualTo(NotificationKind.CLOSE_DAY)
        assertThat(AlarmChannel.CLOSE_DAY.ttlMin).isEqualTo(120)
    }

    @Test
    fun `A-6 Sunday spacing - the weekly notice at 20_55 and at 21_00 waits for close-day`() {
        val sunday = LocalDate.of(2026, 12, 6)
        val settings = GateSettings(quiet)

        fun weekly(now: Long, posted: Long?) = NotificationGate.decide(
            NotificationKind.WEEKLY_SUMMARY,
            now,
            zone,
            settings,
            GateState(closeDay = CloseDayMark(21 * h, posted)),
        )
        // Before close-day rings: wait until its minute + 1.
        assertThat(weekly(at(sunday, 20, 55), null)).isEqualTo(GateDecision.HoldUntil(at(sunday, 21, 1)))
        // Close-day posted at 21:00: wait 30 min after it.
        assertThat(weekly(at(sunday, 21), at(sunday, 21))).isEqualTo(GateDecision.HoldUntil(at(sunday, 21, 30)))
        // Close-day did not post (nothing open): at 21:01 the weekly notice goes.
        assertThat(weekly(at(sunday, 21, 1), null)).isEqualTo(GateDecision.Post(silent = false))
        // Long before, or long after: as before.
        assertThat(weekly(at(sunday, 20, 29), null)).isEqualTo(GateDecision.Post(silent = false))
        assertThat(weekly(at(sunday, 21, 30), at(sunday, 21))).isEqualTo(GateDecision.Post(silent = false))
        // Yesterday's close-day post doesn't hold today's notice.
        assertThat(weekly(at(sunday, 21, 10), at(sunday.minusDays(1), 21))).isEqualTo(GateDecision.Post(silent = false))
        // Other kinds ignore it.
        assertThat(
            NotificationGate.decide(
                NotificationKind.MEAL,
                at(sunday, 20, 55),
                zone,
                settings,
                GateState(closeDay = CloseDayMark(21 * h, null)),
            ),
        ).isEqualTo(GateDecision.Post(silent = false))
    }
}
