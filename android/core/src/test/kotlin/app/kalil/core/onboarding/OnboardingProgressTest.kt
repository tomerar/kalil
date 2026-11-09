package app.kalil.core.onboarding

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T432 (G27): where onboarding stands is persisted as one string and read back safely. */
class OnboardingProgressTest {
    @Test
    fun `SM-F-01 a swipe-away at PROFILE resumes at PROFILE, the goal part, not at Today`() {
        val saved = OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.PROFILE, profileSubStep = 1).encode()
        assertThat(OnboardingProgress.decode(saved))
            .isEqualTo(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.PROFILE, 1))
    }

    @Test
    fun `SM-F-01 every path and step round-trips`() {
        OnboardingPath.entries.forEach { path ->
            path.steps.forEach { step ->
                val p = OnboardingProgress(path, step)
                assertThat(OnboardingProgress.decode(p.encode())).isEqualTo(p)
            }
        }
    }

    @Test
    fun `SM-F-01 nothing saved - not started`() {
        assertThat(OnboardingProgress.decode(null)).isNull()
        assertThat(OnboardingProgress.decode("")).isNull()
        assertThat(OnboardingProgress.decode("  ")).isNull()
    }

    @Test
    fun `SM-F-01 unknown values are tolerated, never thrown`() {
        assertThat(OnboardingProgress.decode("FUTURE/PROFILE/1"))
            .isEqualTo(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.PROFILE, 1))
        assertThat(OnboardingProgress.decode("RESTORED/NEW_STEP/0"))
            .isEqualTo(OnboardingProgress(OnboardingPath.RESTORED, OnboardingStep.WELCOME, 0))
        assertThat(OnboardingProgress.decode("FRESH/PROFILE/x"))
            .isEqualTo(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.PROFILE, 0))
        assertThat(OnboardingProgress.decode("garbage"))
            .isEqualTo(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.WELCOME, 0))
        assertThat(OnboardingProgress.decode("FRESH/DAY/1/extra"))
            .isEqualTo(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.DAY, 0))
    }

    @Test
    fun `SM-F-01 a step off the path resumes at the next step on it, the sub-step is clamped`() {
        assertThat(OnboardingProgress.decode("RESTORED/PROFILE/1"))
            .isEqualTo(OnboardingProgress(OnboardingPath.RESTORED, OnboardingStep.REMINDERS, 0))
        assertThat(OnboardingProgress.decode("FRESH/PROFILE/7"))
            .isEqualTo(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.PROFILE, 1))
        assertThat(OnboardingProgress.decode("FRESH/PROFILE/-3"))
            .isEqualTo(OnboardingProgress(OnboardingPath.FRESH, OnboardingStep.PROFILE, 0))
        assertThat(OnboardingProgress(OnboardingPath.EXISTING, OnboardingStep.DAY).encode())
            .isEqualTo("EXISTING/REMINDERS/0")
    }

    @Test
    fun `G27 the stored names stay stable`() {
        assertThat(OnboardingStep.entries.map { it.name })
            .containsExactly("WELCOME", "FOLDER", "PROFILE", "DAY", "REMINDERS", "PHOTO").inOrder()
        assertThat(OnboardingPath.entries.map { it.name }).containsExactly("FRESH", "RESTORED", "EXISTING").inOrder()
    }
}
