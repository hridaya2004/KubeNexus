package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow

/**
 * Generic access to any Kubernetes resource the app models.
 *
 * One implementation serves every [ResourceKind]: listing, live updates,
 * describe, create and delete are written once rather than per resource.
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

    /** Deletes one object from the cluster; observers see it go through the watch. */
    suspend fun delete(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit>

    /**
     * Creates every object in [manifest] (YAML or JSON, one or more documents),
     * each in the namespace its own metadata names. The kind of each document is
     * read from the manifest; creation stops at the first failure. Kinds without
     * a screen of their own are only accepted as the [formType], the kind the form was for.
     */
    suspend fun create(
        clusterId: String?,
        manifest: String,
        formType: ResourceType? = null,
    ): Result<Unit>

    /**
     * The first reason the cluster has to refuse an object in [manifest], without creating any.
     * Unlike [create], it also refuses a field that the kind does not have.
     */
    suspend fun checkCreate(
        clusterId: String?,
        manifest: String,
        formType: ResourceType? = null,
    ): Result<Unit>

    /**
     * Applies [mergePatch], a JSON merge patch (RFC 7386), to one object: a key set to null
     * is removed, any other key is set, and the rest of the object is left as it is.
     */
    suspend fun patch(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<Unit>

    /** Creates a Job from the template of CronJob [name] and returns the Job's name. */
    suspend fun startCronJob(clusterId: String?, namespace: String, name: String): Result<String>

    /**
     * The object as editable JSON. Fails for a sensitive kind, whose values must not be shown
     * as one document.
     */
    suspend fun editableManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<EditableManifest>

    /**
     * Saves [editedText], the edited form of [original], as a merge patch of only what changed.
     * Succeeds without calling the cluster when nothing changed.
     */
    suspend fun patchManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        original: EditableManifest,
        editedText: String,
    ): Result<Unit>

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
