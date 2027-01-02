package dev.hridaya.kubenexus.domain.favorites

class MoveFavoriteResourceUseCase(
    private val repository: FavoriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String, toIndex: Int) =
        repository.moveFavorite(typeKey, toIndex)
}
