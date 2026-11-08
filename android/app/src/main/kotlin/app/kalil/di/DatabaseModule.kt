package app.kalil.di

import android.content.Context
import app.kalil.data.KalilDatabase
import app.kalil.data.KalilDatabaseFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // one provider per DAO
object DatabaseModule {
    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): KalilDatabase = KalilDatabaseFactory.create(context)

    @Provides fun profileDao(db: KalilDatabase) = db.profileDao()

    @Provides fun foodEntryDao(db: KalilDatabase) = db.foodEntryDao()

    @Provides fun foodItemDao(db: KalilDatabase) = db.foodItemDao()

    @Provides fun libraryFoodDao(db: KalilDatabase) = db.libraryFoodDao()

    @Provides fun waterEntryDao(db: KalilDatabase) = db.waterEntryDao()

    @Provides fun weightEntryDao(db: KalilDatabase) = db.weightEntryDao()

    @Provides fun dayStatusDao(db: KalilDatabase) = db.dayStatusDao()

    @Provides fun mealWindowDao(db: KalilDatabase) = db.mealWindowDao()

    @Provides fun targetHistoryDao(db: KalilDatabase) = db.targetHistoryDao()

    @Provides fun claudeMessageDao(db: KalilDatabase) = db.claudeMessageDao()

    @Provides fun weeklySummaryDao(db: KalilDatabase) = db.weeklySummaryDao()
}
