package dev.hridaya.kubenexus.data.favourites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.data.source.local.readablePreferences
import dev.hridaya.kubenexus.domain.favourites.FavouriteResourcesRepository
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
internal class FavouriteResourcesRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val dispatcherProvider: DispatcherProvider,
) : FavouriteResourcesRepository {

    override fun getFavouritesStream(): Flow<List<String>> = dataStore.readablePreferences
        .map { preferences -> preferences.favourites() }
        .distinctUntilChanged()
        .flowOn(dispatcherProvider.io)

    override suspend fun addFavourite(typeKey: String) {
        requireStorable(typeKey)
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                val current = preferences.favourites()
                if (typeKey !in current) {
                    preferences[KEY_FAVOURITES] = (current + typeKey).joinToString(SEPARATOR)
                }
            }
        }
    }

    override suspend fun removeFavourite(typeKey: String) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                preferences[KEY_FAVOURITES] =
                    (preferences.favourites() - typeKey).joinToString(SEPARATOR)
            }
        }
    }

    override suspend fun moveFavourite(typeKey: String, toIndex: Int) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                val current = preferences.favourites().toMutableList()
                if (current.remove(typeKey)) {
                    current.add(toIndex.coerceIn(0, current.size), typeKey)
                    preferences[KEY_FAVOURITES] = current.joinToString(SEPARATOR)
                }
            }
        }
    }

    private fun requireStorable(typeKey: String) {
        require(typeKey.isNotBlank() && SEPARATOR !in typeKey) { "Not a resource type key: '$typeKey'" }
    }

    private fun Preferences.favourites(): List<String> {
        val stored = this[KEY_FAVOURITES] ?: return DEFAULT_FAVOURITES
        return stored.split(SEPARATOR).filter { it.isNotBlank() }
    }

    companion object {
        val KEY_FAVOURITES = stringPreferencesKey("key_favourite_resources")
        private const val SEPARATOR = ","

        private val DEFAULT_FAVOURITES = listOf(
            ResourceKinds.Pods,
            ResourceKinds.Deployments,
            ResourceKinds.Services,
        ).map { it.type.key }
    }
}
