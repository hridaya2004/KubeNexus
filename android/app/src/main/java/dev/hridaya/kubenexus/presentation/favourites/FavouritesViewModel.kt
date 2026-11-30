package dev.hridaya.kubenexus.presentation.favourites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.usecase.AddFavouriteResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.ObserveFavouriteResourcesUseCase
import dev.hridaya.kubenexus.domain.usecase.RemoveFavouriteResourceUseCase
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavouritesViewModel @Inject constructor(
    observeFavouriteResources: ObserveFavouriteResourcesUseCase,
    private val addFavouriteResource: AddFavouriteResourceUseCase,
    private val removeFavouriteResource: RemoveFavouriteResourceUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    /** Null until loaded, so the screen does not flash its empty state. */
    val favourites: StateFlow<List<ResourcePresentation<*>>?> = observeFavouriteResources()
        .map { keys -> keys.mapNotNull { key -> ResourceCatalog.all.find { it.kind.type.key == key } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun onAction(action: FavouritesUiAction) {
        when (action) {
            is FavouritesUiAction.AddFavourite -> addFavourite(action.presentation)
            is FavouritesUiAction.RemoveFavourite -> removeFavourite(action.presentation)
        }
    }

    private fun addFavourite(presentation: ResourcePresentation<*>) {
        viewModelScope.launch(dispatcherProvider.main) {
            addFavouriteResource(presentation.kind.type.key)
        }
    }

    private fun removeFavourite(presentation: ResourcePresentation<*>) {
        viewModelScope.launch(dispatcherProvider.main) {
            removeFavouriteResource(presentation.kind.type.key)
        }
    }
}
