package app.kalil.core.onboarding

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 003 U-O-17 (F01_U2): "Step X of Y" follows the path he took and never overshoots. */
class OnboardingPathTest {
    @Test
    fun `F01_U2 fresh install - six steps in order`() {
        assertThat(OnboardingStep.entries.map { OnboardingPath.FRESH.position(it) })
            .containsExactly(1 to 6, 2 to 6, 3 to 6, 4 to 6, 5 to 6, 6 to 6).inOrder()
    }

    @Test
    fun `F01_U2 restored phone - three steps, the reminders step is 2 of 3`() {
        assertThat(OnboardingPath.RESTORED.position(OnboardingStep.WELCOME)).isEqualTo(1 to 3)
        assertThat(OnboardingPath.RESTORED.position(OnboardingStep.REMINDERS)).isEqualTo(2 to 3)
        assertThat(OnboardingPath.RESTORED.position(OnboardingStep.PHOTO)).isEqualTo(3 to 3)
    }

    @Test
    fun `F01_U2 a profile already on the phone - four steps, a step off the path never shows more than the total`() {
        assertThat(OnboardingPath.EXISTING.position(OnboardingStep.REMINDERS)).isEqualTo(3 to 4)
        assertThat(OnboardingPath.EXISTING.position(OnboardingStep.DAY)).isEqualTo(3 to 4)
        assertThat(OnboardingPath.RESTORED.position(OnboardingStep.PHOTO).first).isAtMost(3)
    }
}
