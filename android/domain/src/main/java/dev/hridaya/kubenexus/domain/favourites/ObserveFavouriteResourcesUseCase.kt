package dev.hridaya.kubenexus.domain.favourites

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** Type keys of the favourite resource kinds, in the order they were added. */
class ObserveFavouriteResourcesUseCase @Inject constructor(
    private val repository: FavouriteResourcesRepository,
) {
    operator fun invoke(): Flow<List<String>> = repository.getFavouritesStream()
}
