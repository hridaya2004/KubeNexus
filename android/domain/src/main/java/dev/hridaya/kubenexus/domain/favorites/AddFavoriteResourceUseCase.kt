package dev.hridaya.kubenexus.domain.favorites

class AddFavoriteResourceUseCase(
    private val repository: FavoriteResourcesRepository,
) {
    suspend operator fun invoke(typeKey: String) = repository.addFavorite(typeKey)
}
