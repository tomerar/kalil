package app.kalil.core.release

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T093: "What's new" shows once after an update — never on a fresh install, never twice. */
class WhatsNewTest {
    @Test
    fun `base version drops the dev and debug suffixes`() {
        assertThat(WhatsNew.base("0.7.0-dev.42")).isEqualTo("0.7.0")
        assertThat(WhatsNew.base("0.7.0-debug")).isEqualTo("0.7.0")
        assertThat(WhatsNew.base("0.7.0")).isEqualTo("0.7.0")
    }

    @Test
    fun `shown once after an update, not on a fresh install or before setup`() {
        assertThat(WhatsNew.shouldShow(lastSeen = "0.6.0", current = "0.7.0-dev.3", onboardingDone = true)).isTrue()
        assertThat(WhatsNew.shouldShow("0.7.0", "0.7.0-dev.4", true)).isFalse() // already seen this version
        assertThat(WhatsNew.shouldShow(null, "0.7.0", true)).isFalse() // fresh install / first run: just remember
        assertThat(WhatsNew.shouldShow("0.6.0", "0.7.0", onboardingDone = false)).isFalse()
    }
}
