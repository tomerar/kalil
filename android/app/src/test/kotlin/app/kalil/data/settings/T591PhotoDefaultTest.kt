package app.kalil.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.kalil.data.local.DeviceLocalStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * 010 T591 (FR-L50, K-18, NC-5, A-16): meal photos go to GitHub only when he chose it. A new install reads "off";
 * an install that already syncs (the key absent, a data repo set) keeps the 1.8.0 behaviour — pinned on once, so
 * nobody is flipped. The one-shot flag is install-local (DeviceLocalStore).
 */
class T591PhotoDefaultTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.store() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            java.io.File(tmp.newFolder(), "s.preferences_pb")
        },
    )

    private fun local() = DeviceLocalStore(tmp.newFolder())

    private suspend fun SettingsStore.photos() = settings.first().sharePhotosWithClaude

    @Test
    fun `F57_G3 A-16 fresh install - photo sharing is off`() = runTest {
        val s = store()
        assertThat(s.photos()).isFalse()
        s.pinPhotoDefault(local())
        assertThat(s.photos()).isFalse()
    }

    @Test
    fun `A-16 upgrade with sync already set up - stays on`() = runTest {
        val s = store()
        s.setDataRepo("someone/kalil-data")
        s.pinPhotoDefault(local())
        assertThat(s.photos()).isTrue()
    }

    @Test
    fun `A-16 upgrade without sync - off, and a sync set up later starts off`() = runTest {
        val s = store()
        val l = local()
        s.pinPhotoDefault(l)
        s.setDataRepo("someone/kalil-data")
        s.pinPhotoDefault(l) // once per install: a later start never pins
        assertThat(s.photos()).isFalse()
    }

    @Test
    fun `A-16 his own choice is never changed`() = runTest {
        val s = store()
        s.setDataRepo("someone/kalil-data")
        s.setSharePhotos(false)
        s.pinPhotoDefault(local())
        assertThat(s.photos()).isFalse()
    }
}
