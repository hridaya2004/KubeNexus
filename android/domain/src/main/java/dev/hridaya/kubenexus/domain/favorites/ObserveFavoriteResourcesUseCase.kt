package dev.hridaya.kubenexus.domain.favorites

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** Type keys of the favorite resource kinds, in the order they were added. */
class ObserveFavoriteResourcesUseCase @Inject constructor(
    private val repository: FavoriteResourcesRepository,
) {
    operator fun invoke(): Flow<List<String>> = repository.getFavoritesStream()
}
