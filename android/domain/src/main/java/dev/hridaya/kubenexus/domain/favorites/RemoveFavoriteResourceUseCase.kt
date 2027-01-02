package dev.hridaya.kubenexus.domain.favorites

class RemoveFavoriteResourceUseCase(
    private val repository: FavoriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String) = repository.removeFavorite(typeKey)
}
