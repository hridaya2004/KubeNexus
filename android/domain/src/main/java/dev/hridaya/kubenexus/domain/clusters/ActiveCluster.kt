package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.onError
import dev.hridaya.kubenexus.core.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

data class ActiveClusterState(
    /** False until the saved clusters have been read once. */
    val isLoaded: Boolean = false,
    val cluster: Cluster? = null,
    val status: ClusterConnectionStatus = ClusterConnectionStatus.OFFLINE,
) {
    /** False once the cluster is known to be out of reach, so not while it is still being asked. */
    val isReachable: Boolean
        get() = status == ClusterConnectionStatus.CONNECTED ||
            status == ClusterConnectionStatus.CONNECTING
}

/**
 * The cluster the app works with and whether it answers, decided here for every screen.
 *
 * The status is checked when another cluster becomes active and when the network returns, and
 * follows from every [refresh], [switchTo] and [test] of the active cluster.
 */
@Singleton
class ActiveCluster @Inject constructor(
    private val getActiveCluster: GetActiveClusterUseCase,
    private val setActiveCluster: SetActiveClusterUseCase,
    private val testConnection: TestClusterConnectionUseCase,
    private val checkHealth: CheckClusterHealthUseCase,
    private val refreshWorkloads: RefreshWorkloadsUseCase,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(ActiveClusterState())
    val state: StateFlow<ActiveClusterState> = _state.asStateFlow()

    // Everything below runs on the main thread, so it needs no locks.
    private var isOnline = true

    // Questions to a cluster are numbered. Once a question is settled, by its answer or because
    // the cluster or the network changed, late answers to it and to older ones are ignored.
    private var lastAsked = 0
    private var lastSettled = 0

    init {
        scope.launch(dispatcherProvider.main) {
            try {
                getActiveCluster().collect { cluster ->
                    if (cluster?.id == _state.value.cluster?.id) {
                        _state.update { it.copy(isLoaded = true, cluster = cluster) }
                    } else {
                        check { it.copy(isLoaded = true, cluster = cluster) }
                    }
                }
            } finally {
                // Clusters that cannot be read must not keep every screen waiting.
                _state.update { it.copy(isLoaded = true) }
            }
        }
        scope.launch(dispatcherProvider.main) {
            networkMonitor.isOnline.collect { online ->
                if (online == isOnline) return@collect
                isOnline = online
                check()
            }
        }
    }

    /** The active cluster's id, once the saved clusters have been read. */
    suspend fun id(): String? = state.first { it.isLoaded }.cluster?.id

    /** Reads the active cluster's namespaces and pods again. Without a cluster it does nothing. */
    suspend fun refresh(): Result<Unit> = toTheEnd {
        val clusterId = id() ?: return@toTheEnd Result.Success(Unit)
        awaitAnswer()
        ask(clusterId) { refreshWorkloads(clusterId) }
    }

    /** Makes [clusterId] the active cluster if it answers. If not, the current one stays. */
    suspend fun switchTo(clusterId: String): Result<Unit> = toTheEnd {
        awaitAnswer()
        ask(clusterId) { setActiveCluster(clusterId) }.onError { check() }
    }

    /** Tries to connect to any saved cluster, active or not. */
    suspend fun test(clusterId: String): Result<String> = toTheEnd {
        ask(clusterId) { testConnection(clusterId) }
    }

    /** Asks the active cluster again whether it answers. What is shown stays until it does. */
    fun recheck() {
        scope.launch(dispatcherProvider.main) { id()?.let { askHealth(it) } }
    }

    /** Applies [change], then finds out whether the cluster it leaves active answers. */
    private fun check(change: (ActiveClusterState) -> ActiveClusterState = { it }) {
        lastSettled = lastAsked
        val clusterId = _state.updateAndGet {
            val changed = change(it)
            changed.copy(
                status = when {
                    changed.cluster == null -> ClusterConnectionStatus.OFFLINE
                    isOnline -> ClusterConnectionStatus.CONNECTING
                    else -> ClusterConnectionStatus.DISCONNECTED
                },
            )
        }.cluster?.id
        if (clusterId != null && isOnline) {
            scope.launch(dispatcherProvider.main) { askHealth(clusterId) }
        }
    }

    private suspend fun askHealth(clusterId: String) = ask(clusterId) {
        checkHealth(clusterId).flatMap { health ->
            if (health.isLive && health.isReady) {
                Result.Success(health)
            } else {
                Result.Error(AppError.Network(health.statusMessage))
            }
        }
    }

    private fun awaitAnswer() {
        lastSettled = lastAsked
        _state.update { it.copy(status = ClusterConnectionStatus.CONNECTING) }
    }

    private suspend fun <T> ask(clusterId: String, question: suspend () -> Result<T>): Result<T> {
        val number = ++lastAsked
        val answer = question()
        if (number > lastSettled && clusterId == _state.value.cluster?.id) {
            lastSettled = number
            // A cluster that refuses a request did answer it.
            val isUp = answer.isSuccess || answer.exceptionOrNull() is AppError.Forbidden
            _state.update {
                it.copy(
                    status = if (isUp) {
                        ClusterConnectionStatus.CONNECTED
                    } else {
                        ClusterConnectionStatus.DISCONNECTED
                    },
                )
            }
        }
        return answer
    }

    /** Outlives the screen that asked, so that closing it cannot leave the status at connecting. */
    private suspend fun <T> toTheEnd(block: suspend () -> T): T =
        scope.async(dispatcherProvider.main) { block() }.await()
}
