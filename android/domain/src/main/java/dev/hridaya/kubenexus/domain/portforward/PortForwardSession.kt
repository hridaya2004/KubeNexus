package dev.hridaya.kubenexus.domain.portforward

/** Lifecycle of one globally-tracked port-forward tunnel. */
enum class PortForwardSessionStatus {
    /** Request accepted, waiting for the local listener. */
    STARTING,

    /** The local listener on 127.0.0.1 is accepting connections. */
    READY,

    /** The tunnel failed; [ActivePortForwardSession.message] carries the reason. */
    ERROR,

    /**
     * The tunnel is closed. After a user stop the row lingers only long enough to
     * undo it; one that failed, or could not be restarted, keeps the reason in
     * [ActivePortForwardSession.message] and stays until dismissed.
     */
    STOPPED,
}

/** Snapshot of one tunnel to a Service, through the pod that serves it. */
data class ActivePortForwardSession(
    val handleId: String,
    /** Cluster the tunnel was opened on, so it is only shown against that cluster's objects. */
    val clusterId: String? = null,
    val namespace: String,
    val serviceName: String,
    val podName: String,
    val localPort: Int,
    val remotePort: Int,
    val status: PortForwardSessionStatus = PortForwardSessionStatus.STARTING,
    val message: String? = null,
    /** Port dialed on the pod; a service's [remotePort] can map to a different one. */
    val podPort: Int = remotePort,
) {
    val isStopped: Boolean get() = status == PortForwardSessionStatus.STOPPED
    val isActive: Boolean get() = !isStopped
}
