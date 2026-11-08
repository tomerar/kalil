package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ai.AiStatsFile
import app.kalil.core.ai.AiStats
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/** T110 preventive controls that live on the phone (docs/risks.md). */
@RunWith(AndroidJUnit4::class)
class RiskControlsTest : FlowTest() {
    @Test
    fun `R03 AI health counts survive between calls and roll after 7 days`() {
        AiStatsFile.record(ctx, "2026-11-06", ok = true)
        AiStatsFile.record(ctx, "2026-11-07", ok = false)
        assertThat(AiStatsFile.week(ctx, "2026-11-07")).isEqualTo(AiStats.Week(1, 1))
        assertThat(AiStatsFile.week(ctx, "2026-11-20")).isEqualTo(AiStats.Week(0, 0))
    }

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

        repeat(6) { app.kalil.notify.ReminderLog.fired(ctx, app.kalil.core.model.ReminderType.WATER, 1L) }
        repeat(3) { app.kalil.notify.ReminderLog.missed(ctx, app.kalil.core.model.ReminderType.WATER, 1L) }
        hours(24) // Sunday 11-08
        checks.run()
        assertThat(
            notifications().map {
                it.extras.getString("android.title")
            },
        ).contains("Some reminders didn't arrive")
        assertThat(app.kalil.notify.ReminderLog.week(ctx)).isEqualTo(0 to 0) // counted per week

        hours(24 * 24) // 2026-12-02 → passed the 1st; move to the 1st exactly
        t.moveTo(java.time.ZoneId.of("Asia/Bangkok"))
        val first = java.time.LocalDate.of(2026, 12, 1)
        while (t.dayClock.stamp().logicalDay != first.toString()) hours(-24)
        checks.run()
        assertThat(notifications().map { it.extras.getString("android.title") }).contains("Monthly restore drill")
    }
}
