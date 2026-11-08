package app.kalil.di

import app.kalil.sync.DefaultGitHubClientFactory
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.OutboxImporter
import app.kalil.sync.PullStep
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {
    @Binds abstract fun clients(impl: DefaultGitHubClientFactory): GitHubClientFactory

    @Multibinds abstract fun pullSteps(): Set<PullStep>

    @Binds @IntoSet
    abstract fun outbox(impl: OutboxImporter): PullStep
}
