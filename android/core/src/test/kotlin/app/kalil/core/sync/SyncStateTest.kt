package app.kalil.core.sync

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T432: the sync state is derived from saved inputs, never stored (D-54, R3). */
class SyncStateTest {
    @Test
    fun `no repository - NotConfigured whatever else is saved`() {
        assertThat(SyncState.derive(repoSet = false, tokenDecryptable = true, adoptedForRepo = true))
            .isEqualTo(SyncState.NotConfigured)
        assertThat(SyncState.derive(repoSet = false, tokenDecryptable = false, adoptedForRepo = false))
            .isEqualTo(SyncState.NotConfigured)
    }

    @Test
    fun `SM-D-05 an unadopted phone with a working token always gets the Restore or Replace choice`() {
        // The choice comes only from adoption: no remote_exists flag that a pull could clear.
        assertThat(SyncState.derive(repoSet = true, tokenDecryptable = true, adoptedForRepo = false))
            .isEqualTo(SyncState.NeedsChoice)
    }

    @Test
    fun `SM-D-05 only an adopted phone may write pull steps or push`() {
        assertThat(SyncState.derive(repoSet = true, tokenDecryptable = true, adoptedForRepo = true))
            .isEqualTo(SyncState.Adopted)
        assertThat(SyncState.Adopted.canWrite).isTrue()
        assertThat(SyncState.NeedsChoice.canWrite).isFalse()
        assertThat(SyncState.TokenMissing.canWrite).isFalse()
        assertThat(SyncState.NotConfigured.canWrite).isFalse()
    }

    @Test
    fun `SM-D-06 after a reinstall the repo name is back but the token is not - TokenMissing, not NotConfigured`() {
        assertThat(SyncState.derive(repoSet = true, tokenDecryptable = false, adoptedForRepo = false))
            .isEqualTo(SyncState.TokenMissing)
    }

    @Test
    fun `SM-D-06 an undecryptable token is missing even on an adopted phone`() {
        assertThat(SyncState.derive(repoSet = true, tokenDecryptable = false, adoptedForRepo = true))
            .isEqualTo(SyncState.TokenMissing)
    }
}
