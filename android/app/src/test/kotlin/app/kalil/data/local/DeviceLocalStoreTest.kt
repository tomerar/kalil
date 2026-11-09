package app.kalil.data.local

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** T433a (G4, B6): install-specific state never travels; the one-time copy runs only on a real upgrade. */
class DeviceLocalStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private class Legacy(var values: LegacyDeviceLocal, private val update: Boolean) : LegacySource {
        val cleared = mutableListOf<Boolean>()

        override suspend fun read() = values

        override suspend fun clear(fresh: Boolean) {
            cleared += fresh
            values = LegacyDeviceLocal()
        }

        override fun isPackageUpdate() = update
    }

    private val old = LegacyDeviceLocal(
        adoptedFolder = "content://kalil",
        lastPush = 1_000L,
        lastSnapshotPush = 900L,
        backupCounts = mapOf("food_entry" to 40),
        deviceId = "device-1",
    )

    @Test
    fun `a real 1_3 upgrade copies the values once and removes the old keys`() = runTest {
        val legacy = Legacy(old, update = true)
        val store = DeviceLocalStore(tmp.newFolder(), legacy)
        assertThat(store.adoptedFolder()).isEqualTo("content://kalil")
        assertThat(store.pushCursor()).isEqualTo(1_000L)
        assertThat(store.snapshotCursor()).isEqualTo(900L)
        assertThat(store.lastBackupCounts()).containsExactly("food_entry", 40)
        assertThat(store.deviceId()).isEqualTo("device-1")
        assertThat(store.realUpgrade()).isTrue()
        assertThat(legacy.cleared).containsExactly(false) // the push time stays for Settings
    }

    @Test
    fun `SM-D-01 Auto Backup keys on a fresh install are never trusted`() = runTest {
        val legacy = Legacy(old, update = false) // a reinstall: the DataStore came back from Auto Backup
        val store = DeviceLocalStore(tmp.newFolder(), legacy)
        assertThat(store.adoptedFolder()).isNull()
        assertThat(store.pushCursor()).isNull()
        assertThat(store.lastBackupCounts()).isEmpty()
        assertThat(store.deviceId()).isNotEqualTo("device-1")
        assertThat(store.realUpgrade()).isFalse()
        assertThat(legacy.cleared).containsExactly(true)
    }

    @Test
    fun `B6 later updates of a 1_4 install never copy again - leftovers are deleted`() = runTest {
        val dir = tmp.newFolder()
        val first = DeviceLocalStore(dir, Legacy(LegacyDeviceLocal(), update = false))
        val id = first.installId()
        val legacy = Legacy(old, update = true) // keys came back somehow; the package was updated
        val again = DeviceLocalStore(dir, legacy)
        assertThat(again.installId()).isEqualTo(id)
        assertThat(again.adoptedFolder()).isNull()
        assertThat(again.realUpgrade()).isFalse()
        assertThat(legacy.cleared).containsExactly(false)
    }

    @Test
    fun `the push cursor moves only by compare-and-set - a reset in between wins`() = runTest {
        val store = DeviceLocalStore(tmp.newFolder())
        assertThat(store.advancePushCursor(expected = null, to = 10, snapshot = true)).isTrue()
        store.clearPushCursors() // a restore while the upload ran
        assertThat(store.advancePushCursor(expected = 10, to = 20, snapshot = false)).isFalse()
        assertThat(store.pushCursor()).isNull()
    }

    @Test
    fun `NEW-05 no coroutine Mutex - the store is safe to call inside a Room transaction (B5)`() {
        val mutexes = DeviceLocalStore::class.java.declaredFields
            .filter { kotlinx.coroutines.sync.Mutex::class.java.isAssignableFrom(it.type) }
            .map { it.name }
        assertThat(mutexes).isEmpty()
    }

    @Test
    fun `NEW-05 guard - many first readers at once still make one install and copy the 1_3 values once`() = runTest {
        val legacy = Legacy(old, update = true)
        val store = DeviceLocalStore(tmp.newFolder(), legacy)
        val ids = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            List(16) { async { store.installId() } }.awaitAll()
        }
        assertThat(ids.toSet()).hasSize(1)
        assertThat(store.adoptedFolder()).isEqualTo("content://kalil")
        assertThat(store.realUpgrade()).isTrue()
    }
}
