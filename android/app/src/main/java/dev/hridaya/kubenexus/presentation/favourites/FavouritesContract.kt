package dev.hridaya.kubenexus.presentation.favourites

import dev.hridaya.kubenexus.presentation.resources.Favourite

sealed interface FavouritesUiAction {
    data class AddFavourite(val presentation: Favourite) : FavouritesUiAction
    data class RemoveFavourite(val presentation: Favourite) : FavouritesUiAction
    data class MoveFavourite(val presentation: Favourite, val toIndex: Int) :
        FavouritesUiAction
}
