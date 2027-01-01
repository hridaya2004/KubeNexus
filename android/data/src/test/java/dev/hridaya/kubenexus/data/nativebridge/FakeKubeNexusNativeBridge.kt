package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.core.common.result.AppError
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
 * Reusable test double for [KubeNexusNativeBridge].
 *
 * Every method has a benign default so a test can override only what it
 * exercises. This replaces four near-identical full-interface fakes that had to
 * be edited in lockstep whenever the bridge changed.
 */
internal open class FakeKubeNexusNativeBridge : KubeNexusNativeBridge {

    private var isInitialized = false

    override fun initialize() {
        isInitialized = true
    }

    override fun listResources(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        labelSelector: String,
    ): Result<String> = Result.Success(EMPTY_LIST_JSON)

    override fun watchResources(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        resourceVersion: String,
        listener: WatchListener,
    ): Result<WatchHandle> = Result.Success(WatchHandle {})

    override fun getResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<String> = Result.Error(AppError.NotFound("${type.kind} '$name' not found"))

    override fun createResource(
        rawKubeconfig: String,
        type: ResourceType,
        manifest: String,
    ): Result<String> = Result.Success(manifest)

    override fun checkResource(
        rawKubeconfig: String,
        type: ResourceType,
        manifest: String,
    ): Result<Unit> = Result.Success(Unit)

    override fun patchResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<String> = Result.Success(mergePatch)

    override fun deleteResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<Unit> = Result.Success(Unit)

    override fun listEvents(
        rawKubeconfig: String,
        namespace: String,
        involvedKind: String,
        involvedName: String,
    ): Result<String> = Result.Success(EMPTY_LIST_JSON)

    override fun createNamespace(rawKubeconfig: String, name: String): Result<Unit> =
        Result.Success(Unit)

    override fun listNamespaces(rawKubeconfig: String): Result<List<Namespace>> =
        Result.Success(emptyList())

    override fun listApiResources(rawKubeconfig: String): Result<List<ApiResource>> =
        Result.Success(emptyList())

    override fun topPod(
        rawKubeconfig: String,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?> = Result.Success(null)

    override fun openApiSchemaJson(rawKubeconfig: String): Result<String> =
        Result.Error(AppError.Unknown("OpenAPI schema not configured"))

    override fun scaleDeployment(
        rawKubeconfig: String,
        namespace: String,
        name: String,
        replicas: Int,
    ): Result<Unit> = Result.Success(Unit)

    override fun restartDeployment(
        rawKubeconfig: String,
        namespace: String,
        name: String,
    ): Result<Unit> = Result.Success(Unit)

    override fun getPodLogs(
        rawKubeconfig: String,
        container: ContainerRef,
        tailLines: Long,
        isPrevious: Boolean,
    ): Result<String> = Result.Success("")

    override fun streamPodLogs(
        rawKubeconfig: String,
        container: ContainerRef,
        tailLines: Long,
        listener: LogStreamListener,
    ): Result<LogStreamHandle> = Result.Success(LogStreamHandle {})

    override fun startExecSession(
        rawKubeconfig: String,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession> = Result.Error(AppError.Unknown("exec unavailable on the JVM"))

    override fun startPortForward(
        rawKubeconfig: String,
        namespace: String,
        podName: String,
        localPort: Int,
        remotePort: Int,
        listener: PortForwardListener,
    ): Result<String> = Result.Error(AppError.Unknown("port-forward unavailable on the JVM"))

    override fun stopPortForward(handleId: String): Result<Unit> = Result.Success(Unit)

    override fun ping(rawKubeconfig: String): Result<String> =
        Result.Success("Cluster ready & healthy (Kubernetes v1.30.0)")

    override fun hasAdminAccess(rawKubeconfig: String): Result<Boolean> = Result.Success(false)

    override fun createLimitedKubeconfig(
        adminKubeconfig: String,
        access: LimitedAccess,
    ): Result<String> = Result.Success(adminKubeconfig)

    override fun checkHealth(rawKubeconfig: String): Result<ClusterHealth> = Result.Success(
        ClusterHealth(
            isLive = true,
            isReady = true,
            isHealthy = true,
            serverVersion = "v1.30.0",
            statusMessage = "Ready",
        ),
    )

    companion object {
        const val EMPTY_LIST_JSON = """{"items":[]}"""
    }
}
