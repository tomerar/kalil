package app.kalil.core.notify

import app.kalil.core.layout.LifeMode
import app.kalil.core.messages.DeliveryConfig
import app.kalil.core.messages.MessageDeliveryPolicy
import app.kalil.core.messages.PendingMessage
import app.kalil.core.model.MessagePriority
import app.kalil.core.model.MessageType
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.notify.GateDecision.Drop
import app.kalil.core.notify.GateDecision.HoldUntil
import app.kalil.core.notify.GateDecision.Post
import app.kalil.core.notify.NotificationKind.CLAUDE
import app.kalil.core.notify.NotificationKind.CRAVING
import app.kalil.core.notify.NotificationKind.DAILY_CHECK
import app.kalil.core.notify.NotificationKind.FAST_ONGOING
import app.kalil.core.notify.NotificationKind.FAST_PHASE
import app.kalil.core.notify.NotificationKind.MEAL
import app.kalil.core.notify.NotificationKind.MOVEMENT
import app.kalil.core.notify.NotificationKind.WATER
import app.kalil.core.notify.NotificationKind.WEEKLY_SUMMARY
import app.kalil.core.notify.NotificationKind.WEEKLY_TARGET
import app.kalil.core.notify.NotificationKind.WEIGH_IN
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderRules
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** T431 (G16, SM-T-03, T-05, T-06): one gate for every notification. Quiet hours 22:30–07:00. */
class NotificationGateTest {
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val jerusalem = ZoneId.of("Asia/Jerusalem")
    private val quiet = QuietHours(22 * 60 + 30, 7 * 60)
    private val min = 60_000L
    private val hour = 60 * min

    private fun at(h: Int, m: Int = 0, day: Int = 7, month: Int = 11, zone: ZoneId = bangkok) =
        LocalDateTime.of(2026, month, day, h, m).atZone(zone).toInstant().toEpochMilli()

    private fun settings(mode: LifeMode = LifeMode.NORMAL, disabled: Set<NotificationKind> = emptySet()) =
        GateSettings(quiet = quiet, lifeMode = mode, disabled = disabled)

    private fun decide(
        kind: NotificationKind,
        now: Long,
        s: GateSettings = settings(),
        state: GateState = GateState(),
        zone: ZoneId = bangkok,
    ) = NotificationGate.decide(kind, now, zone, s, state)

    // ---- G16 matrix (table test) ----

    private val night = at(23) // quiet
    private val noon = at(12) // not quiet
    private val quietEnd = at(7, day = 8)
    private val silent = Post(silent = true)
    private val loud = Post(silent = false)
    private val held = HoldUntil(quietEnd)

    /** kind → expected decision in: quiet/Normal, quiet/Sick, day/Normal, day/Sick, day/Break, day/Travel. */
    private val matrix: Map<NotificationKind, List<GateDecision>> = mapOf(
        MEAL to listOf(Drop, Drop, loud, Drop, Drop, Drop),
        WATER to listOf(Drop, Drop, loud, loud, loud, loud),
        WEIGH_IN to listOf(Drop, Drop, loud, loud, loud, loud),
        FAST_PHASE to listOf(Drop, Drop, loud, loud, loud, loud),
        FAST_ONGOING to listOf(silent, silent, loud, loud, loud, loud),
        MOVEMENT to listOf(Drop, Drop, loud, Drop, Drop, loud),
        CRAVING to listOf(Drop, Drop, loud, Drop, Drop, loud),
        WEEKLY_TARGET to listOf(held, Drop, loud, Drop, Drop, loud),
        WEEKLY_SUMMARY to listOf(held, held, loud, loud, loud, loud),
        DAILY_CHECK to listOf(Drop, Drop, loud, loud, loud, loud),
        CLAUDE to listOf(held, held, loud, loud, loud, loud),
        NotificationKind.CLOSE_DAY to listOf(Drop, Drop, loud, Drop, Drop, loud),
        // 009 A-4: never dropped by a life mode; in quiet hours only with ringsInQuiet (MedReminderRulesTest).
        NotificationKind.MEDICATION to listOf(Drop, Drop, loud, loud, loud, loud),
        NotificationKind.MED_TASK to listOf(Drop, Drop, loud, loud, loud, loud),
        // 016 FR-MA51: the evening notice always posts, always silent (its own low channel).
        NotificationKind.MEDICATION_EVE to listOf(silent, silent, silent, silent, silent, silent),
    )

    private val situations = listOf(
        "quiet/NORMAL" to (night to LifeMode.NORMAL),
        "quiet/SICK" to (night to LifeMode.SICK),
        "day/NORMAL" to (noon to LifeMode.NORMAL),
        "day/SICK" to (noon to LifeMode.SICK),
        "day/BREAK" to (noon to LifeMode.BREAK),
        "day/TRAVEL" to (noon to LifeMode.TRAVEL),
    )

    @Test
    fun `G16 matrix covers every kind`() {
        assertThat(matrix.keys).containsExactlyElementsIn(NotificationKind.entries)
    }

    @Test
    fun `F27_B1 G16 matrix - every kind in every situation`() {
        for ((kind, expected) in matrix) {
            situations.forEachIndexed { i, (name, case) ->
                val (now, mode) = case
                assertWithMessage("$kind in $name").that(decide(kind, now, settings(mode))).isEqualTo(expected[i])
            }
        }
    }

    @Test
    fun `F27_M1 T447a life-mode rule - Travel drops only meal nags (FR-D09), Sick and Break follow G16`() {
        val travel = NotificationKind.entries.filter { decide(it, noon, settings(LifeMode.TRAVEL)) == Drop }
        assertThat(travel).containsExactly(MEAL)
        val sick = NotificationKind.entries.filter { decide(it, noon, settings(LifeMode.SICK)) == Drop }
        assertThat(sick).containsExactly(MEAL, MOVEMENT, CRAVING, WEEKLY_TARGET, NotificationKind.CLOSE_DAY)
    }

    @Test
    fun `G16 quiet Break behaves like quiet Sick`() {
        for (kind in NotificationKind.entries) {
            assertWithMessage("$kind").that(decide(kind, night, settings(LifeMode.BREAK)))
                .isEqualTo(decide(kind, night, settings(LifeMode.SICK)))
        }
    }

    @Test
    fun `a kind turned off is dropped, even when quiet would hold it`() {
        assertThat(decide(WATER, noon, settings(disabled = setOf(WATER)))).isEqualTo(Drop)
        assertThat(decide(CLAUDE, night, settings(disabled = setOf(CLAUDE)))).isEqualTo(Drop)
        assertThat(decide(MEAL, noon, settings(disabled = setOf(WATER)))).isEqualTo(loud)
    }

    // ---- Claude hourly counter (no new global cap: habit reminders are uncapped) ----

    @Test
    fun `Claude over its hourly limit waits until the oldest of the last N posts is an hour old`() {
        val sent = (1..6).map { noon - it * 5 * min } // 6 in the last 30 min
        assertThat(decide(CLAUDE, noon, state = GateState(recentPosts = sent)))
            .isEqualTo(HoldUntil(noon - 30 * min + hour))
        assertThat(decide(CLAUDE, noon, state = GateState(recentPosts = sent.drop(1)))).isEqualTo(loud)
    }

    @Test
    fun `habit reminders are never capped by the counter`() {
        val sent = (1..20).map { noon - it * min }
        assertThat(decide(WATER, noon, state = GateState(recentPosts = sent))).isEqualTo(loud)
    }

    @Test
    fun `Calm intensity lowers the Claude limit`() {
        val sent = listOf(noon - 10 * min, noon - 20 * min)
        val calm = settings().copy(intensity = NotificationIntensity.CALM)
        assertThat(
            decide(CLAUDE, noon, calm, GateState(recentPosts = sent)),
        ).isEqualTo(HoldUntil(noon - 20 * min + hour))
    }

    // ---- SM-T-05: quietEnd DST-correct ----

    @Test
    fun `F28_E1 SM-T-05 fall-back night - quiet ends at 07 00 local, not 06 00 (old start-of-day plus 420 min)`() {
        // Asia/Jerusalem leaves DST on Sun 2026-10-25 at 02:00 → 01:00 (a 25-hour day).
        val now = at(23, day = 24, month = 10, zone = jerusalem)
        val end = NotificationGate.quietEnd(now, jerusalem, quiet)
        assertThat(end).isEqualTo(at(7, day = 25, month = 10, zone = jerusalem))
        val old = LocalDate.of(2026, 10, 25).atStartOfDay(jerusalem).plusMinutes(7 * 60L).toInstant().toEpochMilli()
        assertThat(old).isEqualTo(at(6, day = 25, month = 10, zone = jerusalem)) // the bug: still inside quiet hours
        assertThat(NotificationGate.isQuiet(old, jerusalem, quiet)).isTrue()
        assertThat(NotificationGate.isQuiet(end, jerusalem, quiet)).isFalse()
    }

    @Test
    fun `F28_E1 SM-T-05 spring-forward night - quiet ends at 07 00 local, not 08 00`() {
        // Asia/Jerusalem enters DST on Fri 2026-03-27 at 02:00 → 03:00 (a 23-hour day).
        val now = at(23, day = 26, month = 3, zone = jerusalem)
        assertThat(
            NotificationGate.quietEnd(now, jerusalem, quiet),
        ).isEqualTo(at(7, day = 27, month = 3, zone = jerusalem))
    }

    @Test
    fun `SM-T-05 a held Claude message wakes once at 07 00 on the fall-back night (no 06 00 wake-up loop)`() {
        val now = at(23, day = 24, month = 10, zone = jerusalem)
        val m =
            PendingMessage("m", MessageType.NUDGE, MessagePriority.NORMAL, now - min, null, "m", now - 2 * min, null)
        val cfg = DeliveryConfig(zone = jerusalem)
        val wake = MessageDeliveryPolicy.plan(listOf(m), emptyList(), now, cfg).nextWakeAt!!
        assertThat(wake).isEqualTo(at(7, day = 25, month = 10, zone = jerusalem))
        assertThat(MessageDeliveryPolicy.plan(listOf(m), emptyList(), wake, cfg).notify).isNotEmpty()
    }

    @Test
    fun `SM-T-05 quiet end in the repeated hour is the next one after now`() {
        // Quiet 00:00–01:30 on the fall-back night: 01:00–02:00 happens twice.
        val q = QuietHours(0, 90)
        val firstPass = at(0, 30, day = 25, month = 10, zone = jerusalem)
        val end = NotificationGate.quietEnd(firstPass, jerusalem, q)
        assertThat(end).isEqualTo(firstPass + hour) // 01:30 first pass (earlier offset)
        val secondPass = firstPass + 2 * hour // 01:30 second pass is the same wall time an hour later
        val again = NotificationGate.quietEnd(secondPass - 15 * min, jerusalem, q) // 01:15 second pass
        assertThat(again).isEqualTo(secondPass) // not the first 01:30, which is already in the past
    }

    @Test
    fun `isQuiet wraps midnight and ignores an empty window`() {
        assertThat(NotificationGate.isQuiet(at(22, 29), bangkok, quiet)).isFalse()
        assertThat(NotificationGate.isQuiet(at(22, 30), bangkok, quiet)).isTrue()
        assertThat(NotificationGate.isQuiet(at(6, 59), bangkok, quiet)).isTrue()
        assertThat(NotificationGate.isQuiet(at(7), bangkok, quiet)).isFalse()
        assertThat(NotificationGate.isQuiet(at(3), bangkok, QuietHours(0, 0))).isFalse()
    }

    // ---- SM-T-06: weekly target goes through the gate ----

    @Test
    fun `F28_R4 SM-T-06 weekly target at 23 00 is held until quiet end, not posted at night`() {
        assertThat(decide(WEEKLY_TARGET, at(23, 15))).isEqualTo(HoldUntil(quietEnd))
    }

    @Test
    fun `F28_R4 SM-T-06 weekly target in Sick or Break is dropped (no kcal while resting)`() {
        assertThat(decide(WEEKLY_TARGET, noon, settings(LifeMode.SICK))).isEqualTo(Drop)
        assertThat(decide(WEEKLY_TARGET, noon, settings(LifeMode.BREAK))).isEqualTo(Drop)
    }

    // ---- SM-T-03: snooze bound to its logical day ----

    @Test
    fun `F28_R2 SM-T-03 Later at 22 20 lands in quiet hours - the old rule moved it to 07 00 tomorrow, now dropped`() {
        val now = at(22, 20)
        val oldMinute = ReminderRules.snoozeUntil(22 * 60 + 20, 30, quiet)
        assertThat(oldMinute).isEqualTo(24 * 60 + 7 * 60) // the bug: 07:00 next day, about last night's dinner
        val snooze = NotificationGate.snooze(now, bangkok, 30, quiet)
        assertThat(snooze).isEqualTo(Snooze(until = quietEnd, logicalDay = LocalDate.of(2026, 11, 7)))
        assertThat(decide(MEAL, quietEnd, state = GateState(snooze = snooze))).isEqualTo(Drop)
    }

    @Test
    fun `SM-T-03 a snooze within the same day holds until due, then posts`() {
        val snooze = NotificationGate.snooze(at(13), bangkok, 30, quiet)
        assertThat(snooze).isEqualTo(Snooze(at(13, 30), LocalDate.of(2026, 11, 7)))
        assertThat(decide(WATER, at(13, 10), state = GateState(snooze = snooze))).isEqualTo(HoldUntil(at(13, 30)))
        assertThat(decide(WATER, at(13, 30), state = GateState(snooze = snooze))).isEqualTo(loud)
    }

    @Test
    fun `F28_R2 SM-T-03 a snooze after midnight stays on the logical day until 04 00`() {
        // 00:30 belongs to the previous logical day (day start 04:00); the snooze is still alive at 01:00.
        val q = QuietHours(2 * 60, 7 * 60)
        val snooze = NotificationGate.snooze(at(0, 30, day = 8), bangkok, 30, q)
        assertThat(snooze.logicalDay).isEqualTo(LocalDate.of(2026, 11, 7))
        assertThat(decide(WATER, at(1, day = 8), GateSettings(quiet = q), GateState(snooze = snooze))).isEqualTo(loud)
    }
}
