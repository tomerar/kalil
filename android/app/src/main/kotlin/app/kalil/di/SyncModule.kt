package app.kalil.di

import android.content.Context
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.local.LegacySource
import app.kalil.data.settings.SettingsStore
import app.kalil.sync.DefaultGitHubClientFactory
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.OutboxImporter
import app.kalil.sync.PullStep
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {
    @Binds abstract fun clients(impl: DefaultGitHubClientFactory): GitHubClientFactory

    @Multibinds abstract fun pullSteps(): Set<PullStep>

    @Binds @IntoSet
    abstract fun outbox(impl: OutboxImporter): PullStep

    @Binds @IntoSet
    abstract fun foodKnowledge(impl: app.kalil.coach.FoodKnowledge): PullStep
}

@Module
@InstallIn(SingletonComponent::class)
object DeviceLocalModule {
    /** T433a (G4): install-specific state in noBackupFilesDir; ≤ 1.3 keys copied once on a real upgrade (B6). */
    @Provides
    @Singleton
    fun deviceLocal(
        @ApplicationContext context: Context,
        settings: SettingsStore,
    ): DeviceLocalStore = DeviceLocalStore(
        context.noBackupFilesDir,
        object : LegacySource {
            override suspend fun read() = settings.legacyDeviceLocal()

            override suspend fun clear(fresh: Boolean) {
                settings.clearLegacyDeviceLocal(fresh)
            }

            override fun isPackageUpdate(): Boolean = runCatching {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                info.lastUpdateTime > info.firstInstallTime
            }.getOrDefault(false)
        },
    )
}
