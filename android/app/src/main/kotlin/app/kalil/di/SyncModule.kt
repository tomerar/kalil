package app.kalil.di

import android.content.Context
import app.kalil.sync.DefaultGitHubClientFactory
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.OutboxImporter
import app.kalil.sync.PullStep
import app.kalil.sync.SyncAdoption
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
object SyncAdoptionModule {
    @Provides
    @Singleton
    fun adoption(
        @ApplicationContext context: Context,
    ): SyncAdoption = SyncAdoption(context.noBackupFilesDir)
}
