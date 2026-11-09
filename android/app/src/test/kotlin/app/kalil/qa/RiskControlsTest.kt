package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/** T110 preventive controls that live on the phone (docs/risks.md). */
@RunWith(AndroidJUnit4::class)
class RiskControlsTest : FlowTest() {
    @Test
    fun `R02 R04 R19 daily self-checks - token once, weekly reliability, monthly drill`() = runTest {
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val settings = settings(backgroundScope)
        settings.setOnboardingDone(true)
        settings.setDataRepo("o/r")
        settings.setTokenExpiry("2026-11-20") // 13 days from Sat 2026-11-07
        val checks = app.kalil.health.SelfChecks(
            ctx,
            settings,
            t.dayClock,
            app.kalil.notify.ReminderRepository(t.db, t.dayClock),
        )
        checks.run()
        assertThat(
            notifications().map {
                it.extras.getString("android.title")
            },
        ).containsExactly("Claude's access to your data")
        checks.run() // same day again: not repeated
        assertThat(notifications()).hasSize(1)

        // SM-T-12: a rolling 7-day window in the device-local ledger (6 arrived, 3 never did).
        val now = t.clock.millis()
        app.kalil.notify.AlarmLedger(ctx).update { s ->
            s.copy(
                outcomes = List(6) { app.kalil.notify.OutcomeRecord("WATER", now - it * 60_000L, true) } +
                    List(3) { app.kalil.notify.OutcomeRecord("WATER", now - (10 + it) * 60_000L, false) },
            )
        }
        hours(24) // Sunday 11-08
        checks.run()
        assertThat(
            notifications().map {
                it.extras.getString("android.title")
            },
        ).contains("Some reminders didn't arrive")
        val alerts = {
            notifications().count { it.extras.getString("android.title") == "Some reminders didn't arrive" }
        }
        hours(24)
        checks.run() // the next day: at most one alert a week
        assertThat(alerts()).isEqualTo(1)

        hours(24 * 24) // 2026-12-02 → passed the 1st; move to the 1st exactly
        t.moveTo(java.time.ZoneId.of("Asia/Bangkok"))
        val first = java.time.LocalDate.of(2026, 12, 1)
        while (t.dayClock.stamp().logicalDay != first.toString()) hours(-24)
        checks.run()
        assertThat(notifications().map { it.extras.getString("android.title") }).contains("Monthly restore drill")
    }
}
