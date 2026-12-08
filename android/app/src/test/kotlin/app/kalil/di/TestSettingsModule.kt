package app.kalil.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.kalil.data.settings.SettingsStore
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Singleton

/**
 * BUG-205: every Hilt test gets a settings DataStore held in memory. The real one writes `settings.preferences_pb.tmp`
 * and renames it over the old file; on the owner's Windows PC something on the host briefly opens the fresh file and
 * the rename fails (1–2 random tests per full run). These tests check screens and flows, not the file. Tests that DO
 * check persistence, encryption or migration build a file DataStore themselves (BackupServiceTest, RestoreServiceTest,
 * the settings tests…). A Hilt test that must see every stored key (what the file held) injects
 * [InMemoryPreferencesDataStore] itself (T692WalkWritesNothingAppTest).
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [SettingsModule::class])
object TestSettingsModule {
    @Provides
    @Singleton
    fun store(): InMemoryPreferencesDataStore = InMemoryPreferencesDataStore()

    @Provides
    @Singleton
    fun settingsStore(store: InMemoryPreferencesDataStore): SettingsStore = SettingsStore(store)
}

/**
 * DataStore's contract without a file: one writer at a time, a failed transform changes nothing, readers see the
 * latest.
 */
class InMemoryPreferencesDataStore(initial: Preferences = emptyPreferences()) : DataStore<Preferences> {
    private val state = MutableStateFlow(initial)
    private val writer = Mutex()

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        writer.withLock {
            // toPreferences(): a frozen copy, as the real store keeps, so a later edit can't change what was read.
            transform(state.value).toPreferences().also { state.value = it }
        }
}
