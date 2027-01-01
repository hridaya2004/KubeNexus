package dev.hridaya.kubenexus.presentation.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.favorites.AddFavoriteResourceUseCase
import dev.hridaya.kubenexus.domain.favorites.MoveFavoriteResourceUseCase
import dev.hridaya.kubenexus.domain.favorites.ObserveFavoriteResourcesUseCase
import dev.hridaya.kubenexus.domain.favorites.RemoveFavoriteResourceUseCase
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.Favorite
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.allWith
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val observeFavoriteResources: ObserveFavoriteResourcesUseCase,
    private val addFavoriteResource: AddFavoriteResourceUseCase,
    private val removeFavoriteResource: RemoveFavoriteResourceUseCase,
    private val moveFavoriteResource: MoveFavoriteResourceUseCase,
    customResourceCatalog: CustomResourceCatalog,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    /** Null until loaded, so the screen does not flash its empty state. */
    val favorites: StateFlow<List<Favorite>?> = observeFavoriteResources()
        .combine(customResourceCatalog.presentations) { keys, discovered ->
            val known: List<Favorite> =
                ResourceCatalog.allWith(discovered) + ArgoCdFavorite
            keys.mapNotNull { key -> known.find { it.key == key } }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun onAction(action: FavoritesUiAction) {
        when (action) {
            is FavoritesUiAction.AddFavorite -> addFavorite(action.presentation)
            is FavoritesUiAction.RemoveFavorite -> removeFavorite(action.presentation)
            is FavoritesUiAction.MoveFavorite -> moveFavorite(
                action.presentation,
                action.toIndex,
            )
        }
    }

    private fun addFavorite(presentation: Favorite) {
        viewModelScope.launch(dispatcherProvider.main) {
            addFavoriteResource(presentation.key)
        }
    }

    private fun removeFavorite(presentation: Favorite) {
        viewModelScope.launch(dispatcherProvider.main) {
            removeFavoriteResource(presentation.key)
        }
    }

    private fun moveFavorite(presentation: Favorite, toIndex: Int) {
        viewModelScope.launch(dispatcherProvider.main) {
            // A favorite the cluster does not serve is hidden but still stored, so the
            // position on screen is translated to the stored one.
            val target = favorites.value?.getOrNull(toIndex) ?: return@launch
            val storedIndex = observeFavoriteResources().first().indexOf(target.key)
            moveFavoriteResource(presentation.key, storedIndex)
        }
    }
}
