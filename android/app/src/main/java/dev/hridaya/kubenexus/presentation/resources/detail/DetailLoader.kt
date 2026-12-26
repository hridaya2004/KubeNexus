package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GetEventsUseCase
import dev.hridaya.kubenexus.domain.resources.GetRelatedPodsUseCase
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.presentation.common.onReconnected
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a detail screen knows of the object it is about. */
data class DetailState<D : Any>(
    val details: D? = null,
    val isLoading: Boolean = true,
    /** Why the last load failed. [details], if there are any, are from an earlier one. */
    val error: String? = null,
    /** Null while loading, and for a kind whose [details] hold its events. */
    val events: Result<List<K8sEventSummary>>? = null,
    /** Null until asked for and loaded. */
    val pods: Result<List<Pod>>? = null,
) {
    val isRefreshing: Boolean get() = isLoading && details != null
}

/** The state once a load ended with [result]. One that failed keeps the last good details. */
fun <D : Any> DetailState<D>.after(result: Result<D>): DetailState<D> = when (result) {
    is Result.Success -> copy(details = result.data, isLoading = false, error = null)
    is Result.Error -> copy(isLoading = false, error = result.error.message)
}

/** Makes the [DetailLoader] of an object of any kind. */
class DetailLoaders @Inject constructor(
    private val activeCluster: ActiveCluster,
    private val describeResource: DescribeResourceUseCase,
    private val getEvents: GetEventsUseCase,
    private val getRelatedPods: GetRelatedPodsUseCase,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
) {
    /**
     * [withEvents] is for a kind whose details do not hold its events. [onLoaded] follows each
     * successful load, and the next load cancels it.
     */
    fun <D : Any> create(
        scope: CoroutineScope,
        kind: ResourceKind<*, D>,
        namespace: String,
        name: String,
        withEvents: Boolean = false,
        onLoaded: suspend (clusterId: String?, details: D) -> Unit = { _, _ -> },
    ): DetailLoader<D> = DetailLoader(
        scope,
        kind,
        namespace,
        name,
        withEvents,
        onLoaded,
        activeCluster,
        describeResource,
        getEvents,
        getRelatedPods,
        networkMonitor,
        dispatcherProvider,
    )
}

/**
 * Reads one object of the active cluster. A load that fails keeps the last good copy beside the
 * reason, and the return of the network loads again.
 *
 * Nothing is stored, as the object may be a Secret: it lives only in [state].
 */
class DetailLoader<D : Any> internal constructor(
    private val scope: CoroutineScope,
    private val kind: ResourceKind<*, D>,
    private val namespace: String,
    private val name: String,
    private val shouldLoadEvents: Boolean,
    private val onLoaded: suspend (clusterId: String?, details: D) -> Unit,
    private val activeCluster: ActiveCluster,
    private val describeResource: DescribeResourceUseCase,
    private val getEvents: GetEventsUseCase,
    private val getRelatedPods: GetRelatedPodsUseCase,
    networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
) {
    private val _state = MutableStateFlow(DetailState<D>())
    val state: StateFlow<DetailState<D>> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var eventsJob: Job? = null
    private var podsJob: Job? = null

    init {
        scope.launch(dispatcherProvider.main) { networkMonitor.onReconnected(::load) }
    }

    /** Reads the object, its events and, once they were asked for, its pods. */
    fun load() {
        if (shouldLoadEvents) loadEvents()
        if (podsJob != null) readPods()
        _state.update { it.copy(isLoading = true) }
        loadJob?.cancel()
        loadJob = scope.launch(dispatcherProvider.main) {
            val clusterId = activeCluster.id()
            val result = describeResource(clusterId, kind, namespace, name)
            _state.update { it.after(result) }
            if (result is Result.Success) onLoaded(clusterId, result.data)
        }
    }

    fun loadEvents() {
        eventsJob?.cancel()
        eventsJob = scope.launch(dispatcherProvider.main) {
            val events = getEvents(activeCluster.id(), kind.type, namespace, name)
            _state.update { it.copy(events = events) }
        }
    }

    /** Reads the pods the object runs, unless they are there already. */
    fun loadPods() {
        if (_state.value.pods !is Result.Success) readPods()
    }

    private fun readPods() {
        podsJob?.cancel()
        podsJob = scope.launch(dispatcherProvider.main) {
            val pods = getRelatedPods(activeCluster.id(), kind.type, namespace, name)
            _state.update { it.copy(pods = pods) }
        }
    }
}
