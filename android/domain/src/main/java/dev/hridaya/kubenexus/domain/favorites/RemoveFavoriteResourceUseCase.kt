package dev.hridaya.kubenexus.domain.favorites

import javax.inject.Inject

class RemoveFavoriteResourceUseCase @Inject constructor(
    private val repository: FavoriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String) = repository.removeFavorite(typeKey)
}
