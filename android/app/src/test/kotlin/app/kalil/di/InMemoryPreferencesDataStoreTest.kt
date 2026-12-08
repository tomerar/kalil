package app.kalil.di

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** BUG-205: the Hilt tests' in-memory settings store keeps DataStore's contract (no file, so no rename to fail). */
class InMemoryPreferencesDataStoreTest {
    private val key = booleanPreferencesKey("k")

    @Test
    fun `BUG-205 an edit is read back and a failed edit changes nothing`() = runTest {
        val store = InMemoryPreferencesDataStore()
        store.edit { it[key] = true }
        assertThat(store.data.first()[key]).isTrue()

        runCatching {
            store.edit {
                it[key] = false
                error("boom")
            }
        }
        assertThat(store.data.first()[key]).isTrue()
    }
}
