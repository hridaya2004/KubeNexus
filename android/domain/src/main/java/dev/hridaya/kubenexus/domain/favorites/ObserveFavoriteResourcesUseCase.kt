package dev.hridaya.kubenexus.domain.favorites

import kotlinx.coroutines.flow.Flow

/** Type keys of the favorite resource kinds, in the order they were added. */
class ObserveFavoriteResourcesUseCase(
    private val repository: FavoriteResourcesRepository,
) {
    operator fun invoke(): Flow<List<String>> = repository.getFavoritesStream()
}
