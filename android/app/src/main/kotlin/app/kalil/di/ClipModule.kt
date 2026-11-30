package app.kalil.di

import app.kalil.claude.AndroidClipSource
import app.kalil.claude.ClipSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 007 A-22: the clipboard description seam (tests pass a fake). */
@Module
@InstallIn(SingletonComponent::class)
abstract class ClipModule {
    @Binds abstract fun clipSource(impl: AndroidClipSource): ClipSource
}
