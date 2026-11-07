package app.kalil.di

import app.kalil.data.repo.ZoneProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    @Provides fun clock(): Clock = Clock.systemUTC()

    /** Read on every write so a zone change (travel) applies immediately. */
    @Provides fun zoneProvider(): ZoneProvider = ZoneProvider { ZoneId.systemDefault() }
}
