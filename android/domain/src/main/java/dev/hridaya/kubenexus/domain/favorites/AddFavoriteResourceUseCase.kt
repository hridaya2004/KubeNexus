package dev.hridaya.kubenexus.domain.favorites

import javax.inject.Inject

class AddFavoriteResourceUseCase @Inject constructor(
    private val repository: FavoriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String) = repository.addFavorite(typeKey)
}
