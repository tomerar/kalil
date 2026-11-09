package app.kalil.core.notify

import app.kalil.core.model.NotificationIntensity.CALM
import app.kalil.core.model.NotificationIntensity.INTENSE
import app.kalil.core.model.NotificationIntensity.NORMAL
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** DR-02 (FR-086): Calm / Normal / Intense scale reminder frequency; Intense (default) = the owner's own settings. */
class NotificationIntensityRulesTest {
    @Test
    fun `DR-02 water interval - Intense as set, Normal 1,5x, Calm 3x`() {
        assertThat(NotificationIntensityRules.waterIntervalMin(90, INTENSE)).isEqualTo(90)
        assertThat(NotificationIntensityRules.waterIntervalMin(90, NORMAL)).isEqualTo(135)
        assertThat(NotificationIntensityRules.waterIntervalMin(90, CALM)).isEqualTo(270)
        assertThat(NotificationIntensityRules.waterIntervalMin(0, CALM)).isEqualTo(0) // off stays off
    }

    @Test
    fun `DR-02 micro-workouts per day - two thirds and one third, never below one when on`() {
        assertThat(NotificationIntensityRules.microWorkoutsPerDay(3, INTENSE)).isEqualTo(3)
        assertThat(NotificationIntensityRules.microWorkoutsPerDay(3, NORMAL)).isEqualTo(2)
        assertThat(NotificationIntensityRules.microWorkoutsPerDay(3, CALM)).isEqualTo(1)
        assertThat(NotificationIntensityRules.microWorkoutsPerDay(1, CALM)).isEqualTo(1)
        assertThat(NotificationIntensityRules.microWorkoutsPerDay(0, CALM)).isEqualTo(0)
    }

    @Test
    fun `DR-02 Claude hourly limit keeps the old shares (6 → 6, 4, 2) and clamps to 1-10`() {
        assertThat(NotificationIntensityRules.claudeHourlyLimit(6, INTENSE)).isEqualTo(6)
        assertThat(NotificationIntensityRules.claudeHourlyLimit(6, NORMAL)).isEqualTo(4)
        assertThat(NotificationIntensityRules.claudeHourlyLimit(6, CALM)).isEqualTo(2)
        assertThat(NotificationIntensityRules.claudeHourlyLimit(40, INTENSE)).isEqualTo(10)
        assertThat(NotificationIntensityRules.claudeHourlyLimit(0, CALM)).isEqualTo(1)
    }
}
