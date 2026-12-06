package app.kalil.di

import app.kalil.health.HealthConnectReader
import app.kalil.health.HealthReader
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 012 A-30: the Health Connect seam for the watch readers (tests pass a fake). */
@Module
@InstallIn(SingletonComponent::class)
abstract class HealthModule {
    @Binds abstract fun healthReader(impl: HealthConnectReader): HealthReader
}
