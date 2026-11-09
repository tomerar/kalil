package app.kalil.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** The one HTTP client (GitHub sync, Open Food Facts). D-52: no AI service is called from the app any more. */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val TIMEOUT_SECONDS = 60L
    private const val CONNECT_SECONDS = 15L // a slow connect must not eat the whole budget

    @Provides
    @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun openFoodFacts(http: OkHttpClient): app.kalil.food.barcode.OpenFoodFacts =
        app.kalil.food.barcode.OpenFoodFacts(http)
}
