package dev.hridaya.kubenexus.presentation.resources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.usecase.GetAPIResourcesUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Finds the active cluster's custom resources for [CustomResourceCatalog]: the cached API
 * resources show at once, and asking the cluster again, whenever the cluster changes, brings in
 * ones installed since. A failed refresh keeps what is cached.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CustomResourcesViewModel @Inject constructor(
    private val apiResources: GetAPIResourcesUseCase,
    dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val clusterId = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            clusterId
                .flatMapLatest { id ->
                    apiResources.getStream(id).map(::customResourcePresentations)
                }
                .collect(CustomResourceCatalog::update)
        }
        viewModelScope.launch(dispatcherProvider.main) {
            clusterId.filterNotNull().collectLatest { apiResources.refresh(it) }
        }
    }

    fun setCluster(id: String?) {
        clusterId.value = id
    }
}
