package dev.hridaya.kubenexus.data.favorites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.data.source.local.readablePreferences
import dev.hridaya.kubenexus.domain.favorites.FavoriteResourcesRepository
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Stored as one comma-separated preference; defaults to the kinds Home used to list. */
@Singleton
internal class FavoriteResourcesRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val dispatcherProvider: DispatcherProvider,
) : FavoriteResourcesRepository {

    override fun getFavoritesStream(): Flow<List<String>> = dataStore.readablePreferences
        .map { preferences -> preferences.favorites() }
        .distinctUntilChanged()
        .flowOn(dispatcherProvider.io)

    override suspend fun addFavorite(typeKey: String) {
        requireStorable(typeKey)
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                val current = preferences.favorites()
                if (typeKey !in current) {
                    preferences[KEY_FAVORITES] = (current + typeKey).joinToString(SEPARATOR)
                }
            }
        }
    }

    override suspend fun removeFavorite(typeKey: String) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                preferences[KEY_FAVORITES] =
                    (preferences.favorites() - typeKey).joinToString(SEPARATOR)
            }
        }
    }

    override suspend fun moveFavorite(typeKey: String, toIndex: Int) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                val current = preferences.favorites().toMutableList()
                if (current.remove(typeKey)) {
                    current.add(toIndex.coerceIn(0, current.size), typeKey)
                    preferences[KEY_FAVORITES] = current.joinToString(SEPARATOR)
                }
            }
        }
    }

    private fun requireStorable(typeKey: String) {
        require(typeKey.isNotBlank() && SEPARATOR !in typeKey) { "Not a resource type key: '$typeKey'" }
    }

    private fun Preferences.favorites(): List<String> {
        val stored = this[KEY_FAVORITES] ?: return DEFAULT_FAVORITES
        return stored.split(SEPARATOR).filter { it.isNotBlank() }
    }

    companion object {
        val KEY_FAVORITES = stringPreferencesKey("key_favourite_resources")
        private const val SEPARATOR = ","

        private val DEFAULT_FAVORITES = listOf(
            ResourceKinds.Pods,
            ResourceKinds.Deployments,
            ResourceKinds.Services,
        ).map { it.type.key }
    }
}
