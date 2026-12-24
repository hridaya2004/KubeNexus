package dev.hridaya.kubenexus.domain.favourites

import kotlinx.coroutines.flow.Flow

/**
 * The favourites kept on Home: resource kinds, named by
 * [dev.hridaya.kubenexus.domain.resources.ResourceType.key], and integrations, by a key of their own.
 */
interface FavouriteResourcesRepository {

    /** Favourite type keys in the order they were added. */
    fun getFavouritesStream(): Flow<List<String>>

    /** Adds [typeKey] to the end of the favourites; adding an existing favourite changes nothing. */
    suspend fun addFavourite(typeKey: String)

    suspend fun removeFavourite(typeKey: String)

    /** Moves favourite [typeKey] to [toIndex], clamped to the list; a key that is not a favourite changes nothing. */
    suspend fun moveFavourite(typeKey: String, toIndex: Int)
}
