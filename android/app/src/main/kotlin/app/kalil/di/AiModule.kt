package app.kalil.di

import app.kalil.ai.AiProvider
import app.kalil.ai.GeminiProvider
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AiModule {
    private const val TIMEOUT_SECONDS = 60L

    @Provides
    @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun rateLimiter(): app.kalil.core.ai.AiRateLimiter = app.kalil.core.ai.AiRateLimiter()

    @Provides
    @Singleton
    fun aiProvider(http: OkHttpClient, secrets: SecretStore, settings: SettingsStore): AiProvider =
        GeminiProvider(http, secrets, settings)
}

@Module
@InstallIn(SingletonComponent::class)
object FoodDataModule {
    @Provides
    @Singleton
    fun openFoodFacts(
        http: OkHttpClient,
    ): app.kalil.food.barcode.OpenFoodFacts = app.kalil.food.barcode.OpenFoodFacts(http)
}
