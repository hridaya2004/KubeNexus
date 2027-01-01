package dev.hridaya.kubenexus.domain.favorites

import javax.inject.Inject

class MoveFavoriteResourceUseCase @Inject constructor(
    private val repository: FavoriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String, toIndex: Int) =
        repository.moveFavorite(typeKey, toIndex)
}
