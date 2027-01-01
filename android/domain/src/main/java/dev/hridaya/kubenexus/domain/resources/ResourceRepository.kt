package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow

/**
 * Generic access to any Kubernetes resource the app models.
 *
 * One implementation serves every [ResourceKind]: listing, live updates and describe are written
 * once rather than per resource. [ResourceChangeRepository] is its counterpart for changes.
 *
 * Nothing about a resource is stored on the device. Lists are fetched from the
 * cluster and kept current with the API server's watch, so they are empty until
 * the cluster first answers, and while it is unreachable.
 * Behavior that only exists for some kinds (logs, exec, scale) stays in the
 * dedicated repositories.
 */
interface ResourceRepository {

    /**
     * Cold stream of the objects in [scope], ordered by namespace then name.
     *
     * Collecting lists the objects once, emits them, and then follows the cluster's
     * watch so every later change is emitted too; stopping collection stops the
     * watch. If the first list fails, an empty list is emitted once and the list is
     * retried in the background. A [sync] of the same [scope] refreshes it at once.
     */
    fun <S : KubeObjectSummary> observe(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
    ): Flow<List<S>>

    /**
     * Why the live list of [scope] has stopped following the cluster (the watch failed or the
     * list could not be fetched), or null while it is current. Only meaningful while
     * [observe] of the same [scope] is collected, and null otherwise.
     */
    fun observeLiveIssue(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Flow<String?>

    /**
     * Lists [scope] now and hands the result to any [observe] of it, recording the sync time.
     * The result is what the list call reported, so callers can show a failure.
     */
    suspend fun sync(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Result<Unit>

    /** Epoch millis of the last successful list of [kind] on this cluster, since the app started. */
    fun observeLastSynced(clusterId: String?, kind: ResourceKind<*, *>): Flow<Long?>

    /**
     * Lists live objects once, without watching them. [matchLabels] narrows the list the way a
     * Deployment or Service selects its pods.
     */
    suspend fun <S : KubeObjectSummary> list(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
        matchLabels: Map<String, String> = emptyMap(),
    ): Result<List<S>>

    /**
     * Describes one object. Events are best-effort: failing to load them never
     * fails the describe itself.
     */
    suspend fun <D : Any> describe(
        clusterId: String?,
        kind: ResourceKind<*, D>,
        namespace: String,
        name: String,
    ): Result<D>

    /** The events about one object, newest first. */
    suspend fun events(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<K8sEventSummary>>

    /** The newest events of everything in [namespace]. */
    suspend fun namespaceEvents(
        clusterId: String?,
        namespace: String,
    ): Result<List<K8sEventSummary>>

    /**
     * The pods an object leads to: those its selector picks for a Service, and otherwise those it
     * owns, directly or through the workloads it owns, with those of every Service and workload
     * its spec refers to, as a route's does.
     */
    suspend fun relatedPods(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<Pod>>
}
