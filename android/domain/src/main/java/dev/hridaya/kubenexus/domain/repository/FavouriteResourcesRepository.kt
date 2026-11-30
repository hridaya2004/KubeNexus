package dev.hridaya.kubenexus.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * The resource kinds kept on the Favourites screen, named by
 * [dev.hridaya.kubenexus.domain.model.resource.ResourceType.key].
 */
interface FavouriteResourcesRepository {

    /** Favourite type keys in the order they were added. */
    fun getFavouritesStream(): Flow<List<String>>

    /** Adds [typeKey] to the end of the favourites; adding an existing favourite changes nothing. */
    suspend fun addFavourite(typeKey: String)

    suspend fun removeFavourite(typeKey: String)
}
