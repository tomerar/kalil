package app.kalil.di

import android.content.Context
import app.kalil.backup.BackupFolderFactory
import app.kalil.backup.BackupService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object BackupModule {
    @Provides
    fun folderFactory(
        @ApplicationContext context: Context,
    ): BackupFolderFactory = BackupService.safFactory(context)
}
