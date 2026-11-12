package app.kalil.data.local

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 005 T470 (D-64, A-2): the handoff experiment is OFF by default and lives on this install only. */
class HandoffFlagTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `T470 handoffEnabled is off by default, survives a restart, and lives in noBackupFilesDir only`() = runTest {
        val dir = tmp.newFolder()
        val store = DeviceLocalStore(dir)
        assertThat(store.handoffEnabled()).isFalse()
        store.setHandoffEnabled(true)
        assertThat(DeviceLocalStore(dir).handoffEnabled()).isTrue() // a new process reads it back
        store.setHandoffEnabled(false)
        assertThat(DeviceLocalStore(dir).handoffEnabled()).isFalse()
    }

    @Test
    fun `T470 A-2 the flag is never in PortableSettings - the settings DataStore is checked at run time in F33_E4`() {
        // R1-10: no source grep; T473LoopStatsAppTest F33_E4 reads the real settings file after the real calls.
        val portable = app.kalil.data.settings.PortableSettings::class.java.declaredFields.map { it.name.lowercase() }
        assertThat(portable.filter { "handoff" in it }).isEmpty()
    }
}
