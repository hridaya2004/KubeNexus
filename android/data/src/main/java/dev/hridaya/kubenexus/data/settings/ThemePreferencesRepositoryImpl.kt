package dev.hridaya.kubenexus.data.settings

import dev.hridaya.kubenexus.domain.settings.ThemeMode
import dev.hridaya.kubenexus.domain.settings.ThemePreferencesRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

internal class ThemePreferencesRepositoryImpl @Inject constructor(
    private val localDataSource: ThemePreferencesLocalDataSource,
) : ThemePreferencesRepository {
    override fun getThemeModeStream(): Flow<ThemeMode> = localDataSource.getThemeModeStream()
    override fun getAmoledDarkStream(): Flow<Boolean> = localDataSource.getAmoledDarkStream()
    override fun getDynamicColorStream(): Flow<Boolean> = localDataSource.getDynamicColorStream()
    override suspend fun setThemeMode(mode: ThemeMode) = localDataSource.setThemeMode(mode)
    override suspend fun setAmoledDark(enabled: Boolean) = localDataSource.setAmoledDark(enabled)
    override suspend fun setDynamicColor(enabled: Boolean) = localDataSource.setDynamicColor(enabled)
}
