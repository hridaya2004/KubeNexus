package dev.hridaya.kubenexus.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.hridaya.kubenexus.data.favorites.FavoriteResourcesRepositoryImpl
import dev.hridaya.kubenexus.data.logcat.LogcatRepositoryImpl
import dev.hridaya.kubenexus.data.logs.LogPasteRepositoryImpl
import dev.hridaya.kubenexus.data.namespaces.NamespaceFilterRepositoryImpl
import dev.hridaya.kubenexus.data.settings.ThemePreferencesRepositoryImpl
import dev.hridaya.kubenexus.domain.favorites.FavoriteResourcesRepository
import dev.hridaya.kubenexus.domain.logcat.LogcatRepository
import dev.hridaya.kubenexus.domain.logs.LogPasteRepository
import dev.hridaya.kubenexus.domain.namespaces.NamespaceFilterRepository
import dev.hridaya.kubenexus.domain.settings.ThemePreferencesRepository
import javax.inject.Singleton

/** The repositories backed by the device: preferences and this app's own log. */
@Module
@InstallIn(SingletonComponent::class)
internal interface LocalRepositoryModule {

    @Binds
    @Singleton
    fun bindLogcatRepository(impl: LogcatRepositoryImpl): LogcatRepository

    @Binds
    @Singleton
    fun bindThemePreferencesRepository(impl: ThemePreferencesRepositoryImpl): ThemePreferencesRepository

    @Binds
    @Singleton
    fun bindLogPasteRepository(impl: LogPasteRepositoryImpl): LogPasteRepository

    @Binds
    @Singleton
    fun bindFavoriteResourcesRepository(impl: FavoriteResourcesRepositoryImpl): FavoriteResourcesRepository

    @Binds
    @Singleton
    fun bindNamespaceFilterRepository(impl: NamespaceFilterRepositoryImpl): NamespaceFilterRepository
}
