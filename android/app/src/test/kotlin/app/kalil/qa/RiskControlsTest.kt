package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ai.AiStatsFile
import app.kalil.core.ai.AiStats
import com.google.common.truth.Truth.assertThat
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
}
