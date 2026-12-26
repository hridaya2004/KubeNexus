package dev.hridaya.kubenexus.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.data.source.local.readablePreferences
import dev.hridaya.kubenexus.domain.settings.ThemeMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal interface ThemePreferencesLocalDataSource {
    fun getThemeModeStream(): Flow<ThemeMode>
    fun getAmoledDarkStream(): Flow<Boolean>
    fun getDynamicColorStream(): Flow<Boolean>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setAmoledDark(enabled: Boolean)
    suspend fun setDynamicColor(enabled: Boolean)
}

@Singleton
internal class DataStoreThemePreferencesDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val dispatcherProvider: DispatcherProvider,
) : ThemePreferencesLocalDataSource {

    override fun getThemeModeStream(): Flow<ThemeMode> = dataStore.readablePreferences
        .map { preferences ->
            val modeName = preferences[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
            runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        }
        .flowOn(dispatcherProvider.io)

    override fun getAmoledDarkStream(): Flow<Boolean> = dataStore.readablePreferences
        .map { preferences ->
            preferences[KEY_AMOLED_DARK] ?: false
        }
        .flowOn(dispatcherProvider.io)

    override fun getDynamicColorStream(): Flow<Boolean> = dataStore.readablePreferences
        .map { preferences ->
            preferences[KEY_DYNAMIC_COLOR] ?: false
        }
        .flowOn(dispatcherProvider.io)

    override suspend fun setThemeMode(mode: ThemeMode) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                preferences[KEY_THEME_MODE] = mode.name
            }
        }
    }

    override suspend fun setAmoledDark(enabled: Boolean) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                preferences[KEY_AMOLED_DARK] = enabled
            }
        }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                preferences[KEY_DYNAMIC_COLOR] = enabled
            }
        }
    }

    companion object {
        val KEY_THEME_MODE = stringPreferencesKey("key_theme_mode")
        val KEY_AMOLED_DARK = booleanPreferencesKey("key_amoled_dark")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("key_dynamic_color")
    }
}
