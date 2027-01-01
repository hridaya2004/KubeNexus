package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ClusterHealth
import dev.hridaya.kubenexus.domain.clusters.LimitedAccess
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.namespaces.Namespace
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.pods.PodMetricSample
import dev.hridaya.kubenexus.domain.pods.TerminalListener
import dev.hridaya.kubenexus.domain.pods.TerminalSession
import dev.hridaya.kubenexus.domain.resources.ResourceType

/**
 * Receives the lines of a log stream started by [KubeNexusNativeBridge.streamPodLogs], from a
 * native thread. [onDone] is always last, exactly once.
 */
internal interface LogStreamListener {
    fun onLine(line: String)

    fun onError(message: String)

    fun onDone()
}

/**
 * A running native log stream started by [KubeNexusNativeBridge.streamPodLogs].
 * [cancel] closes the underlying HTTP stream and is safe to call more than once.
 */
internal fun interface LogStreamHandle {
    fun cancel()
}

/**
 * Receives the events of a watch started by [KubeNexusNativeBridge.watchResources], from a
 * native thread. [onDone] is always last, exactly once.
 */
internal interface WatchListener {
    /** [type] is ADDED, MODIFIED, DELETED or BOOKMARK; a bookmark carries only a resourceVersion. */
    fun onEvent(type: String, objectJson: String)

    /** The watch failed or the server expired its resourceVersion; the caller should relist. */
    fun onError(message: String)

    fun onDone()
}

/** A running watch started by [KubeNexusNativeBridge.watchResources]; safe to cancel more than once. */
internal fun interface WatchHandle {
    fun cancel()
}

/** A tunnel from 127.0.0.1:[localPort] to [podPort] of a pod. */
internal data class PodTunnel(
    val namespace: String,
    val podName: String,
    val localPort: Int,
    val podPort: Int,
)

/**
 * Any resource, as verbatim Kubernetes JSON and keyed by [ResourceType], so supporting a new kind
 * needs no new bridge method.
 */
internal interface ResourceBridge {
    /**
     * Lists objects of [type] and returns the verbatim Kubernetes list as JSON.
     *
     * A blank [namespace] lists across all namespaces, or the whole cluster for
     * cluster-scoped types. [labelSelector] maps onto the list option of the same
     * name, e.g. "app=web"; blank lists everything.
     */
    fun listResources(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        labelSelector: String = "",
    ): Result<String>

    /**
     * Follows changes to [type] objects after [resourceVersion] and returns immediately; see
     * [WatchListener]. A blank [namespace] watches every namespace, or the whole cluster for
     * cluster-scoped types. The watch has no overall timeout: it runs until the server closes
     * it, it fails, or [WatchHandle.cancel] is called.
     */
    fun watchResources(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        resourceVersion: String,
        listener: WatchListener,
    ): Result<WatchHandle>

    /** Fetches one object of [type] and returns it verbatim as JSON. */
    fun getResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<String>

    /**
     * Creates the single object described by [manifest] (YAML or JSON) in the
     * namespace its own metadata names, and returns the created object as JSON.
     */
    fun createResource(
        rawKubeconfig: String,
        type: ResourceType,
        manifest: String,
    ): Result<String>

    /** Has the API server validate [manifest] as [createResource] would send it, creating nothing. */
    fun checkResource(
        rawKubeconfig: String,
        type: ResourceType,
        manifest: String,
    ): Result<Unit>

    /**
     * Applies [mergePatch], a JSON merge patch (RFC 7386), to one object of [type] and returns
     * the updated object as JSON. A key set to null in the patch is removed from the object.
     */
    fun patchResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<String>

    /** Deletes one object of [type], leaving propagation to the server default. */
    fun deleteResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<Unit>

    /**
     * Lists the events whose involved object is the [involvedKind] named
     * [involvedName] in [namespace], as verbatim Kubernetes list JSON.
     */
    fun listEvents(
        rawKubeconfig: String,
        namespace: String,
        involvedKind: String,
        involvedName: String,
    ): Result<String>
}

/** What only pods and deployments can do. */
internal interface WorkloadBridge {
    /**
     * Fetches metrics.k8s.io usage for a single pod, with container usage
     * summed. Returns null on success when the pod has no usable sample, which
     * is distinct from the request itself failing.
     */
    fun topPod(
        rawKubeconfig: String,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?>

    /**
     * Scales an apps/v1 Deployment to [replicas] count.
     */
    fun scaleDeployment(
        rawKubeconfig: String,
        namespace: String,
        name: String,
        replicas: Int,
    ): Result<Unit>

    /**
     * Triggers a rolling restart for an apps/v1 Deployment by updating the restartedAt annotation.
     */
    fun restartDeployment(
        rawKubeconfig: String,
        namespace: String,
        name: String,
    ): Result<Unit>

    /** Fetches the newest [tailLines] lines of a container, or of its run before the last restart. */
    fun getPodLogs(
        rawKubeconfig: String,
        container: ContainerRef,
        tailLines: Long,
        isPrevious: Boolean,
    ): Result<String>

    /**
     * Starts following live logs for a pod container and returns immediately.
     *
     * The stream has no overall timeout; it runs until the container stops, the
     * connection fails, or [LogStreamHandle.cancel] is called.
     */
    fun streamPodLogs(
        rawKubeconfig: String,
        container: ContainerRef,
        tailLines: Long,
        listener: LogStreamListener,
    ): Result<LogStreamHandle>

    /**
     * Starts an interactive exec session for a specific command with TTY support.
     */
    fun startExecSession(
        rawKubeconfig: String,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession>

    /**
     * Opens [tunnel] and returns its opaque handle id.
     *
     * Readiness is asynchronous: the Go core dials the pod in the background and
     * reports progress through [listener]. Ports are bound as int32 on the Go
     * side, which maps 1:1 onto Kotlin Int.
     */
    fun startPortForward(
        rawKubeconfig: String,
        tunnel: PodTunnel,
        listener: PortForwardListener,
    ): Result<String>

    /**
     * Closes the tunnel behind [handleId]. Stopping an unknown or already
     * closed handle succeeds rather than erroring, so callers can stop
     * unconditionally during cleanup.
     *
     * Handle-based because a forward outlives any single client instance;
     * the registry of live tunnels lives process-wide on the Go side, so this
     * is a package-level call rather than a per-client method.
     */
    fun stopPortForward(handleId: String): Result<Unit>
}

/** The cluster itself, and the client that talks to it. */
internal interface ClusterBridge {
    /**
     * Initializes the Go Mobile Seq context and loads native client bindings.
     */
    fun initialize()

    /**
     * Retrieves existing cluster namespaces from native runtime.
     */
    fun listNamespaces(rawKubeconfig: String): Result<List<Namespace>>

    /**
     * Creates an empty namespace with [name]. The name must be a valid
     * DNS-1123 label; callers validate UX-side, the API server has final say.
     */
    fun createNamespace(rawKubeconfig: String, name: String): Result<Unit>

    /**
     * Retrieves all discovered Kubernetes API resources from native runtime.
     */
    fun listApiResources(rawKubeconfig: String): Result<List<ApiResource>>

    /**
     * Fetches the cluster's OpenAPI v2 schema document verbatim. The document
     * is large; callers are expected to persist it rather than refetch.
     */
    fun openApiSchemaJson(rawKubeconfig: String): Result<String>

    /**
     * Pings the Kubernetes cluster verifying connectivity and health endpoints (/readyz, /livez, /healthz, /version).
     */
    fun ping(rawKubeconfig: String): Result<String>

    /**
     * Returns detailed cluster health inspection data.
     */
    fun checkHealth(rawKubeconfig: String): Result<ClusterHealth>

    /** Whether [rawKubeconfig] may do anything to anything in its cluster. */
    fun hasAdminAccess(rawKubeconfig: String): Result<Boolean>

    /**
     * Uses [adminKubeconfig] to set up a service account with [access], and returns a kubeconfig
     * holding only a token for it.
     */
    fun createLimitedKubeconfig(adminKubeconfig: String, access: LimitedAccess): Result<String>

    /** Drops the cached client for [rawKubeconfig], e.g. when its cluster is deleted. */
    fun forgetClient(rawKubeconfig: String) = Unit
}

/**
 * Bridge interface defining the contract for interacting with the native Go
 * runtime provided by kubenexus.aar.
 *
 * No `client.*` type crosses this seam: they are JNI proxies that cannot exist on the
 * JVM, so callers could not be tested with them.
 */
internal interface KubeNexusNativeBridge :
    ResourceBridge,
    WorkloadBridge,
    ClusterBridge
