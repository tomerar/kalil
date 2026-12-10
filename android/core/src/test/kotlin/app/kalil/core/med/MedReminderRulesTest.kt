package app.kalil.core.med

import app.kalil.core.layout.LifeMode
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.GateDecision
import app.kalil.core.notify.GateSettings
import app.kalil.core.notify.NotificationGate
import app.kalil.core.notify.NotificationKind
import app.kalil.core.reminders.QuietHours
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 009 T563 (FR-RX14…RX17, RX61; A-3, A-4; NC-7 (a)): the gate rules for the module's two kinds, and task times. */
class MedReminderRulesTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val quiet = QuietHours(22 * 60 + 30, 7 * 60)

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun decide(
        kind: NotificationKind,
        time: String,
        mode: LifeMode = LifeMode.NORMAL,
        ringsInQuiet: Boolean = false,
        intensity: NotificationIntensity = NotificationIntensity.INTENSE,
    ) = NotificationGate.decide(
        kind,
        at(time),
        zone,
        GateSettings(quiet, lifeMode = mode, intensity = intensity),
        ringsInQuiet = ringsInQuiet,
    )

    @Test
    fun `F47_M1 a dose posts in every life mode and every intensity (NC-7 a)`() {
        for (mode in LifeMode.entries) {
            for (i in NotificationIntensity.entries) {
                assertThat(decide(NotificationKind.MEDICATION, "2026-11-12T18:00", mode, intensity = i))
                    .isEqualTo(GateDecision.Post(silent = false))
                assertThat(decide(NotificationKind.MED_TASK, "2026-11-12T09:00", mode, intensity = i))
                    .isEqualTo(GateDecision.Post(silent = false))
            }
        }
    }

    @Test
    fun `A-4 a 23_00 dose rings inside quiet hours, its follow-up at 01_00 does not`() {
        assertThat(decide(NotificationKind.MEDICATION, "2026-11-12T23:00", ringsInQuiet = true))
            .isEqualTo(GateDecision.Post(silent = false))
        assertThat(decide(NotificationKind.MEDICATION, "2026-11-13T01:00")).isEqualTo(GateDecision.Drop)
        // Other kinds keep their quiet rules.
        assertThat(decide(NotificationKind.MEAL, "2026-11-12T23:00", ringsInQuiet = true)).isEqualTo(GateDecision.Drop)
    }

    @Test
    fun `A-4 a later asked at 22_15 with quiet from 22_30 comes at 22_45 - never moved to quiet end`() {
        val s = NotificationGate.snooze(at("2026-11-12T22:15"), zone, 30, quiet, moveOutOfQuiet = false)
        assertThat(s.until).isEqualTo(at("2026-11-12T22:45"))
        assertThat(s.logicalDay).isEqualTo(LocalDate.parse("2026-11-12"))
        // Every other "Later" still moves out of quiet hours.
        assertThat(NotificationGate.snooze(at("2026-11-12T22:15"), zone, 30, quiet).until)
            .isEqualTo(at("2026-11-13T07:00"))
    }

    @Test
    fun `A-4 the channels - TTL and kinds, appended last`() {
        assertThat(AlarmChannel.MED_DOSE.kind).isEqualTo(NotificationKind.MEDICATION)
        assertThat(AlarmChannel.MED_DOSE.ttlMin).isEqualTo(180)
        assertThat(AlarmChannel.MED_FOLLOW_UP.kind).isEqualTo(NotificationKind.MEDICATION)
        assertThat(AlarmChannel.MED_FOLLOW_UP.ttlMin).isEqualTo(120)
        assertThat(AlarmChannel.MED_TASK.kind).isEqualTo(NotificationKind.MED_TASK)
        assertThat(AlarmChannel.MED_TASK.ttlMin).isEqualTo(240)
        // 016 FR-MA51 (A-11): the evening notice's kind and channel are appended after them.
        assertThat(AlarmChannel.MED_EVE.kind).isEqualTo(NotificationKind.MEDICATION_EVE)
        assertThat(AlarmChannel.MED_EVE.ttlMin).isEqualTo(120)
        assertThat(NotificationKind.entries.takeLast(3))
            .containsExactly(NotificationKind.MEDICATION, NotificationKind.MED_TASK, NotificationKind.MEDICATION_EVE)
            .inOrder()
        assertThat(AlarmChannel.entries.takeLast(4))
            .containsExactly(
                AlarmChannel.MED_DOSE,
                AlarmChannel.MED_FOLLOW_UP,
                AlarmChannel.MED_TASK,
                AlarmChannel.MED_EVE,
            ).inOrder()
    }

    @Test
    fun `FR-RX61 a task reminder - the day before at 09_00, inside quiet hours planned at quiet end (A-4)`() {
        val due = LocalDate.parse("2026-12-10")
        assertThat(MedTasks.reminderAt(due, 1, 9 * 60, zone, quiet)).isEqualTo(at("2026-12-09T09:00"))
        assertThat(MedTasks.reminderAt(due, 0, 6 * 60, zone, quiet)).isEqualTo(at("2026-12-10T07:00"))
        assertThat(MedTasks.reminderAt(due, 3, 23 * 60, zone, quiet)).isEqualTo(at("2026-12-08T07:00"))
    }

    @Test
    fun `R2 a task Tomorrow - the same wall time a day later, inside quiet hours moved to quiet end (A-4)`() {
        assertThat(MedTasks.tomorrow(at("2026-12-09T09:00"), zone, quiet)).isEqualTo(at("2026-12-10T09:00"))
        assertThat(MedTasks.tomorrow(at("2026-12-09T23:10"), zone, quiet)).isEqualTo(at("2026-12-11T07:00"))
        assertThat(MedTasks.tomorrow(at("2026-12-09T06:30"), zone, quiet)).isEqualTo(at("2026-12-10T07:00"))
    }

    @Test
    fun `FR-RX62 a repeat moves the date by whole months (end of month clamps)`() {
        assertThat(MedTasks.repeat(LocalDate.parse("2026-01-31"), 1)).isEqualTo(LocalDate.parse("2026-02-28"))
        assertThat(MedTasks.repeat(LocalDate.parse("2026-03-15"), 3)).isEqualTo(LocalDate.parse("2026-06-15"))
        assertThat(MedTasks.repeat(LocalDate.parse("2026-03-15"), 12)).isEqualTo(LocalDate.parse("2027-03-15"))
    }
}
