package dev.hridaya.kubenexus.presentation.favorites

import dev.hridaya.kubenexus.presentation.resources.Favorite

sealed interface FavoritesUiAction {
    data class AddFavorite(val presentation: Favorite) : FavoritesUiAction
    data class RemoveFavorite(val presentation: Favorite) : FavoritesUiAction
    data class MoveFavorite(val presentation: Favorite, val toIndex: Int) :
        FavoritesUiAction
}
