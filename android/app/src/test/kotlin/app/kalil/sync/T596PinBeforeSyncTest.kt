package app.kalil.sync

import app.kalil.startSyncAfterPhotoPin
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * T596 L2 (010 A-16): the photo-sharing default is pinned BEFORE the sync scheduler starts, so the first push of a new
 * install can never read the setting before an existing sync install has kept photo sharing on.
 */
class T596PinBeforeSyncTest {
    @Test
    fun `T596 L2 the sync scheduler starts only after the photo default is pinned`() = runTest {
        val order = mutableListOf<String>()
        startSyncAfterPhotoPin(
            pin = {
                delay(1_000) // a slow DataStore write
                order += "pin"
            },
            startSync = { order += "sync" },
        )
        assertThat(order).containsExactly("pin", "sync").inOrder()
    }

    @Test
    fun `T596 L2 a failed pin still starts the sync scheduler`() = runTest {
        var started = false
        startSyncAfterPhotoPin(pin = { error("disk full") }, startSync = { started = true })
        assertThat(started).isTrue()
    }
}
