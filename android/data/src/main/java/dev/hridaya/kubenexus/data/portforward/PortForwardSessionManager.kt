package dev.hridaya.kubenexus.data.portforward

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.data.clusters.ResolvedCluster
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.PortForwardListener
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardKeepAlive
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.portforward.ServiceForwardTarget
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Process-wide manager and single source of truth for all active port-forward sessions.
 *
 * Coordinates between the native bridge and presentation layer, keeping track of
 * forward lifecycles and notifying subscribers of state transitions (ready, error,
 * stopped).
 */
@Singleton
internal class PortForwardSessionManager @Inject constructor(
    private val nativeBridge: KubeNexusNativeBridge,
    @param:ApplicationScope private val externalScope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
    private val keepAlive: PortForwardKeepAlive,
    private val undoWindow: UndoWindow,
) {
    private val _sessions = MutableStateFlow<List<ActivePortForwardSession>>(emptyList())
    val sessions: StateFlow<List<ActivePortForwardSession>> = _sessions.asStateFlow()

    /** Forwards still dialing. The app is kept alive for them too. */
    private val pendingStarts = MutableStateFlow(0)

    val isForwarding: StateFlow<Boolean> =
        combine(
            _sessions,
            pendingStarts,
        ) { list, pending -> pending > 0 || list.any { it.isActive } }
            .distinctUntilChanged()
            .stateIn(externalScope, SharingStarted.Eagerly, false)

    /**
     * Guards [_sessions] together with [earlyUpdates], so an event that races ahead of
     * its session being recorded is never lost.
     */
    private val lock = Any()

    /**
     * Status changes for handles not recorded yet. Go reports a forward's handle only when
     * StartPortForward returns, so a tunnel that closes immediately can report its error or
     * stop before [addSession] runs; those are applied when the session is added.
     */
    private val earlyUpdates =
        mutableMapOf<String, (ActivePortForwardSession) -> ActivePortForwardSession>()

    init {
        externalScope.launch(dispatcherProvider.io) {
            isForwarding.collect { forwarding ->
                if (!forwarding) keepAlive.dismiss()
            }
        }
    }

    private val internalListener = object : PortForwardListener {
        override fun onPortForwardReady(handleId: String, localPort: Int) {
            updateSession(handleId, recordIfUnknown = true) {
                // Also fired when the engine reconnects a lost tunnel, ending its error state.
                if (it.isActive) {
                    it.copy(
                        status = PortForwardSessionStatus.READY,
                        message = null,
                    )
                } else {
                    it
                }
            }
        }

        override fun onPortForwardError(handleId: String, message: String) {
            updateSession(handleId, recordIfUnknown = true) {
                // A connection cut by a stop can report its error after the stop itself.
                if (it.isActive) {
                    it.copy(status = PortForwardSessionStatus.ERROR, message = message)
                } else {
                    it
                }
            }
        }

        override fun onPortForwardStopped(handleId: String, reason: String) {
            updateSession(handleId, recordIfUnknown = true) {
                if (it.isActive) it.stopped(it.message ?: "The connection was closed") else it
            }
        }
    }

    suspend fun start(
        cluster: ResolvedCluster,
        namespace: String,
        serviceName: String,
        localPort: Int,
        servicePort: Int,
        target: ServiceForwardTarget,
    ): Result<String> = startForward(
        rawKubeconfig = cluster.kubeconfig,
        namespace = namespace,
        podName = target.podName,
        localPort = localPort,
        remotePort = target.podPort,
    ) { handleId ->
        ActivePortForwardSession(
            handleId = handleId,
            clusterId = cluster.id,
            namespace = namespace,
            serviceName = serviceName,
            podName = target.podName,
            localPort = localPort,
            remotePort = servicePort,
            podPort = target.podPort,
            status = PortForwardSessionStatus.READY,
        )
    }

    /**
     * Opens a tunnel and records it. Keeping the app alive is requested before dialing,
     * while the user's tap still has it in the foreground: once the dial has taken a while
     * the app may be in the background, where Android refuses to start a service.
     *
     * The native call returns a handle only once the local listener is accepting
     * connections, so a recorded session starts out READY.
     */
    private suspend fun startForward(
        rawKubeconfig: String,
        namespace: String,
        podName: String,
        localPort: Int,
        remotePort: Int,
        session: (handleId: String) -> ActivePortForwardSession,
    ): Result<String> {
        pendingStarts.update { it + 1 }
        try {
            keepAlive.start()
            val result = withContext(dispatcherProvider.io) {
                nativeBridge.startPortForward(
                    rawKubeconfig = rawKubeconfig,
                    namespace = namespace,
                    podName = podName,
                    localPort = localPort,
                    remotePort = remotePort,
                    listener = internalListener,
                )
            }
            if (result is Result.Success) {
                addSession(session(result.data))
            }
            return result
        } finally {
            synchronized(lock) {
                pendingStarts.update { it - 1 }
                if (pendingStarts.value == 0) earlyUpdates.clear()
            }
        }
    }

    /** Closes a tunnel. Its session stays listed for [undoWindow], so [restart] can undo it. */
    suspend fun stop(handleId: String): Result<Unit> {
        // Before the native call, whose own stop event would otherwise read as a failure.
        updateSession(handleId) { it.stopped() }
        val result = withContext(dispatcherProvider.io) { nativeBridge.stopPortForward(handleId) }
        forgetAfterUndoWindow(handleId)
        return result
    }

    /**
     * Reopens a stopped tunnel on the same local port and target, reusing its place in the
     * list. If that fails the session is stopped again, with the reason in its message.
     */
    suspend fun restart(handleId: String, rawKubeconfig: String?) {
        val session = synchronized(lock) {
            val stopped = _sessions.value.find { it.handleId == handleId && it.isStopped } ?: return
            updateSession(handleId) {
                it.copy(status = PortForwardSessionStatus.STARTING, message = null)
            }
            stopped
        }
        if (rawKubeconfig == null) {
            updateSession(handleId) { it.stopped("Its cluster is no longer available") }
            return
        }
        var wasStoppedMeanwhile = false
        val result = startForward(
            rawKubeconfig = rawKubeconfig,
            namespace = session.namespace,
            podName = session.podName,
            localPort = session.localPort,
            remotePort = session.podPort,
        ) { newHandleId ->
            wasStoppedMeanwhile = _sessions.value.none { it.handleId == handleId && it.isActive }
            session.copy(
                handleId = newHandleId,
                status = PortForwardSessionStatus.READY,
                message = null,
            )
        }
        when (result) {
            is Result.Success -> if (wasStoppedMeanwhile) stop(result.data)
            is Result.Error -> updateSession(handleId) {
                if (it.isActive) it.stopped(result.error.message) else it
            }
        }
    }

    /** Drops a stopped session from the list. */
    fun dismiss(handleId: String) = removeSession { it.handleId == handleId && it.isStopped }

    /** Closes every tunnel. Give a [message] when it was not the user's doing. */
    fun stopAll(message: String? = null) {
        val activeHandles = _sessions.value.filter { it.isActive }.map { it.handleId }
        // Mark them stopped right away, so the app need not be kept alive for each native
        // teardown.
        activeHandles.forEach { handleId ->
            updateSession(handleId) { it.stopped(message) }
            forgetAfterUndoWindow(handleId)
        }
        externalScope.launch(dispatcherProvider.io) {
            activeHandles.forEach { handleId ->
                launch { nativeBridge.stopPortForward(handleId) }
            }
        }
    }

    private fun ActivePortForwardSession.stopped(message: String? = null) =
        copy(status = PortForwardSessionStatus.STOPPED, message = message)

    /** A session with a message failed rather than being stopped by the user, so it is kept. */
    private fun forgetAfterUndoWindow(handleId: String) {
        externalScope.launch {
            delay(undoWindow.millis())
            removeSession { it.handleId == handleId && it.isStopped && it.message == null }
        }
    }

    private fun removeSession(predicate: (ActivePortForwardSession) -> Boolean) {
        synchronized(lock) { _sessions.update { list -> list.filterNot(predicate) } }
    }

    /** Lists a new session, in place of any stopped one that held the same local port. */
    private fun addSession(session: ActivePortForwardSession) {
        synchronized(lock) {
            val recorded = earlyUpdates.remove(session.handleId)?.invoke(session) ?: session
            _sessions.update { list ->
                val index = list.indexOfFirst { it.localPort == recorded.localPort }
                if (index < 0) {
                    list + recorded
                } else {
                    list.toMutableList().apply { this[index] = recorded }
                }
            }
        }
    }

    private fun updateSession(
        handleId: String,
        recordIfUnknown: Boolean = false,
        transform: (ActivePortForwardSession) -> ActivePortForwardSession,
    ) {
        synchronized(lock) {
            val list = _sessions.value
            val index = list.indexOfFirst { it.handleId == handleId }
            if (index >= 0) {
                _sessions.value =
                    list.toMutableList().apply { this[index] = transform(this[index]) }
            } else if (recordIfUnknown && pendingStarts.value > 0) {
                val previous = earlyUpdates[handleId]
                earlyUpdates[handleId] =
                    if (previous == null) transform else { session -> transform(previous(session)) }
            }
        }
    }
}
