package app.kalil.core.release

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T093: "What's new" shows once after an update — never on a fresh install, never twice, never stale notes. */
class WhatsNewTest {
    @Test
    fun `base version drops the dev and debug suffixes`() {
        assertThat(WhatsNew.base("0.7.0-dev.42")).isEqualTo("0.7.0")
        assertThat(WhatsNew.base("0.7.0-debug")).isEqualTo("0.7.0")
        assertThat(WhatsNew.base("0.7.0")).isEqualTo("0.7.0")
    }

    @Test
    fun `shown once after an update, not on a fresh install, before setup, or with old notes`() {
        fun show(lastSeen: String?, current: String, done: Boolean = true, updated: Boolean = true) =
            WhatsNew.shouldShow(
                lastSeen,
                notesVersion = "0.7.0",
                current = current,
                onboardingDone = done,
                updatedInstall = updated,
            )
        assertThat(show("0.6.0", "0.7.0-dev.3")).isTrue()
        assertThat(show("0.7.0", "0.7.0-dev.4")).isFalse() // already seen
        assertThat(show(null, "0.7.0", updated = false)).isFalse() // fresh install
        assertThat(show(null, "0.7.0", updated = true)).isTrue() // updated from a build without this feature
        assertThat(show("0.6.0", "0.7.0", done = false)).isFalse()
        assertThat(show("0.7.0", "0.7.1-dev.1")).isFalse() // notes not written for 0.7.1 → nothing stale
    }

    @Test
    fun `009 P13 the module's items only while it is on - nothing about it while off`() {
        val general = listOf("Walking minutes")
        val module = listOf("Medication support")
        assertThat(WhatsNew.items(general, module, moduleOn = false)).containsExactly("Walking minutes")
        assertThat(WhatsNew.items(general, module, moduleOn = true))
            .containsExactly("Walking minutes", "Medication support").inOrder()
        assertThat(WhatsNew.items(emptyList(), module, moduleOn = false)).isEmpty()
    }
}
