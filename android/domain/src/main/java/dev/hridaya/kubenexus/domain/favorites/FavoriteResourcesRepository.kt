package dev.hridaya.kubenexus.domain.favorites

import kotlinx.coroutines.flow.Flow

/**
 * The favorites kept on Home: resource kinds, named by
 * [dev.hridaya.kubenexus.domain.resources.ResourceType.key], and integrations, by a key of their own.
 */
interface FavoriteResourcesRepository {

    /** Favorite type keys in the order they were added. */
    fun getFavoritesStream(): Flow<List<String>>

    /** Adds [typeKey] to the end of the favorites; adding an existing favorite changes nothing. */
    suspend fun addFavorite(typeKey: String)

    suspend fun removeFavorite(typeKey: String)

    /** Moves favorite [typeKey] to [toIndex], clamped to the list; a key that is not a favorite changes nothing. */
    suspend fun moveFavorite(typeKey: String, toIndex: Int)
}
