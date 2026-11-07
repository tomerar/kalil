package app.kalil.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    /** Device zone; tests replace it with a fixed clock. */
    @Provides fun clock(): Clock = Clock.systemDefaultZone()
}
