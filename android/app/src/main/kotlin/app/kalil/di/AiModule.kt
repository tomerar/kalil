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
    private const val CONNECT_SECONDS = 15L // G10: a slow connect must not eat the whole budget

    @Provides
    @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    /** 003 G9: the last 20 AI calls (no key, no image), for the "פרטים" line and the log export. */
    @Provides
    @Singleton
    fun aiDiagnostics(
        @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context,
    ): app.kalil.ai.AiDiagnostics =
        app.kalil.ai.AiDiagnostics(java.io.File(context.filesDir, app.kalil.ai.AiDiagnostics.FILE_NAME))

    @Provides
    @Singleton
    fun rateLimiter(): app.kalil.core.ai.AiRateLimiter = app.kalil.core.ai.AiRateLimiter()

    @Provides
    @Singleton
    fun aiProvider(
        http: OkHttpClient,
        secrets: SecretStore,
        settings: SettingsStore,
        diagnostics: app.kalil.ai.AiDiagnostics,
    ): AiProvider = GeminiProvider(http, secrets, settings, diagnostics = diagnostics)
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
