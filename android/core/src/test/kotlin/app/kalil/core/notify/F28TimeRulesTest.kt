package app.kalil.core.notify

import app.kalil.core.claude.ClaudeMealTime
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import app.kalil.core.reminders.Fire
import app.kalil.core.reminders.MealWindow
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * T448c — F28 time cases at the lowest level that proves them (`:core`, pure): a re-stamp into the DST gap (E3),
 * a meal reminder across midnight (E4) and a Doze-delayed alarm (I4). App-level time cases: F28TimeRobustnessTest.
 */
class F28TimeRulesTest {
    private val jerusalem = ZoneId.of("Asia/Jerusalem")
    private val noQuiet = QuietHours(0, 0)
    private val min = 60_000L

    private fun at(y: Int, m: Int, d: Int, h: Int, mi: Int = 0, zone: ZoneId = jerusalem) =
        LocalDateTime.of(y, m, d, h, mi).atZone(zone).toInstant().toEpochMilli()

    // ---- E3 (B18): re-stamp into the spring-forward gap ---------------------------------------------------------

    @Test
    fun `F28_E3 a meal re-stamped to 02 30 on the spring-forward night gets a valid instant, moved past the gap`() {
        // 2026-03-27 Asia/Jerusalem: 02:00 +02:00 → 03:00 +03:00; 02:30 does not exist on the wall clock.
        val shared = at(2026, 3, 27, 9) // he shares the Claude block the next morning, "time": "02:30"
        val eaten = ClaudeMealTime.eatenAt(2 * 60 + 30, shared, jerusalem)
        val expected = LocalDateTime.of(2026, 3, 27, 3, 30).atOffset(ZoneOffset.ofHours(3)).toInstant().toEpochMilli()
        assertThat(eaten).isEqualTo(expected) // forward by the gap: 03:30 IDT, never an invalid or doubled time
        assertThat(eaten).isLessThan(shared)
        // Still the night of the 26th (before the 04:00 day start), and its offset is the summer one.
        assertThat(LogicalDay.of(eaten, jerusalem)).isEqualTo(LocalDate.of(2026, 3, 26))
        assertThat(LogicalDay.offsetMinutes(eaten, jerusalem)).isEqualTo(180)
        // A wall time in the gap as a reminder/alarm time resolves the same way (AlarmPlan.resolve).
        assertThat(AlarmPlan.resolve(LocalDateTime.of(2026, 3, 27, 2, 30), jerusalem, at(2026, 3, 27, 1)))
            .isEqualTo(expected)
    }

    // ---- E4 (SM-T-15): a meal reminder across midnight -------------------------------------------------------------

    @Test
    fun `F28_E4 a meal reminder at 23 50 plus 15 min wraps to 00 05 - not skipped, still the same logical day`() {
        val zone = ZoneId.of("Asia/Bangkok")
        val reminderAt = at(2026, 11, 7, 23, 50, zone)
        val later = NotificationGate.snooze(reminderAt, zone, 15, noQuiet)
        assertThat(later.until).isEqualTo(at(2026, 11, 8, 0, 5, zone))
        assertThat(later.logicalDay).isEqualTo(LocalDate.of(2026, 11, 7)) // 00:05 is still the 7th (day start 04:00)
        val settings = GateSettings(quiet = noQuiet)
        assertThat(NotificationGate.decide(NotificationKind.MEAL, later.until, zone, settings, GateState(later)))
            .isInstanceOf(GateDecision.Post::class.java)
        // The plan arms it at 00:05 tonight, not tomorrow night.
        val state = AlarmState(channels = listOf(ChannelInput(AlarmChannel.MEAL, snooze = later)))
        assertThat(AlarmPlan.plan(state, reminderAt + min, zone).single().at).isEqualTo(later.until)

        // The regular reminder of a dinner window ending 23:20 (+45 min grace) is 00:05 tonight too.
        val dinner = ReminderSchedule.Meals(listOf(MealWindow(MealSlot.DINNER, 20 * 60, 23 * 60 + 20)))
        assertThat(ReminderRules.next(dinner, 23 * 60 + 30, noQuiet)).isEqualTo(Fire(24 * 60 + 5, MealSlot.DINNER))
        assertThat(AlarmPlan.nextFire(dinner, at(2026, 11, 7, 23, 30, zone), zone, noQuiet)?.at)
            .isEqualTo(at(2026, 11, 8, 0, 5, zone))
    }

    // ---- I4 (SM-T-07): a Doze-delayed alarm ------------------------------------------------------------------------

    @Test
    fun `F28_I4 an alarm Doze delivers 20 min late is still shown within its TTL - older ones are dropped`() {
        val zone = ZoneId.of("Asia/Bangkok")
        val now = at(2026, 11, 7, 14, 5, zone)
        val tomorrow = Due.Wall(LocalDateTime.of(2026, 11, 8, 13, 45))
        val state = AlarmState(
            channels = listOf(
                ChannelInput(AlarmChannel.MEAL, next = tomorrow), // armed 13:45 → 20 min late (TTL 45)
                ChannelInput(AlarmChannel.WATER, next = tomorrow), // armed 13:30 → 35 min late (TTL 30)
                ChannelInput(AlarmChannel.MOVEMENT_MICRO, next = tomorrow), // 13:50 → an older one of its kind
                ChannelInput(AlarmChannel.MOVEMENT_WALK, next = tomorrow), // 14:00 → the latest of the kind
            ),
            ledger = mapOf(
                "MEAL" to LedgerEntry(at(2026, 11, 7, 13, 45, zone)),
                "WATER" to LedgerEntry(at(2026, 11, 7, 13, 30, zone)),
                "MOVEMENT_MICRO" to LedgerEntry(at(2026, 11, 7, 13, 50, zone)),
                "MOVEMENT_WALK" to LedgerEntry(at(2026, 11, 7, 14, 0, zone)),
            ),
        )
        val plan = AlarmPlan.plan(state, now, zone)
        assertThat(plan.filter { it.catchUp }.map { it.channel })
            .containsExactly(AlarmChannel.MEAL, AlarmChannel.MOVEMENT_WALK)
        assertThat(plan.filter { it.catchUp }.map { it.at }.distinct()).containsExactly(now) // shown now, once
        // The dropped ones are not shown late; they keep their next regular time.
        val regular = at(2026, 11, 8, 13, 45, zone)
        assertThat(plan.single { it.channel == AlarmChannel.WATER }).isEqualTo(
            PlannedAlarm(AlarmChannel.WATER, regular, "WATER", AlarmPlan.requestCode(AlarmChannel.WATER)),
        )
        assertThat(plan.single { it.channel == AlarmChannel.MOVEMENT_MICRO }.catchUp).isFalse()
    }
}
