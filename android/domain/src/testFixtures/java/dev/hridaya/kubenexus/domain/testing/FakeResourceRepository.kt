package dev.hridaya.kubenexus.domain.testing

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.domain.resources.EditableManifest
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.ManifestEdit
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceChangeRepository
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import dev.hridaya.kubenexus.domain.resources.ResourceType
import kotlin.reflect.cast
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * An in-memory [ResourceRepository] and [ResourceChangeRepository]: a per-kind cache tests fill with
 * [givenCached], configurable results, and a record of every call.
 */
class FakeResourceRepository :
    ResourceRepository,
    ResourceChangeRepository {

    data class SyncCall(
        val clusterId: String?,
        val kind: ResourceKind<*, *>,
        val scope: NamespaceScope,
    )

    data class ListCall(
        val clusterId: String?,
        val kind: ResourceKind<*, *>,
        val scope: NamespaceScope,
        val matchLabels: Map<String, String>,
    )

    data class ObjectCall(
        val clusterId: String?,
        val kind: ResourceKind<*, *>,
        val namespace: String,
        val name: String,
    )

    data class CreateCall(
        val clusterId: String?,
        val manifest: String,
        val formType: ResourceType? = null,
    )

    data class PatchCall(
        val clusterId: String?,
        val kind: ResourceKind<*, *>,
        val namespace: String,
        val name: String,
        val mergePatch: String,
    )

    private val cache =
        mutableMapOf<ResourceKind<*, *>, MutableStateFlow<List<KubeObjectSummary>>>()
    private val listResults = mutableMapOf<ResourceKind<*, *>, Result<List<KubeObjectSummary>>>()
    private val describeResults = mutableMapOf<ResourceKind<*, *>, Result<Any>>()

    val lastSynced = MutableStateFlow<Long?>(null)
    var syncResult: Result<Unit> = Result.Success(Unit)

    /** Answers each sync; replace it to delay or vary the answer per call. */
    var onSync: suspend (SyncCall) -> Result<Unit> = { syncResult }
    var deleteResult: Result<Unit> = Result.Success(Unit)
    var createResult: Result<Unit> = Result.Success(Unit)
    var checkResult: Result<Unit> = Result.Success(Unit)
    var patchResult: Result<Unit> = Result.Success(Unit)
    var startCronJobResult: Result<String> = Result.Success("started")

    val syncCalls = mutableListOf<SyncCall>()
    val listCalls = mutableListOf<ListCall>()
    val describeCalls = mutableListOf<ObjectCall>()
    val deleteCalls = mutableListOf<ObjectCall>()
    val createCalls = mutableListOf<CreateCall>()
    val patchCalls = mutableListOf<PatchCall>()
    var eventsReads = 0
        private set
    var podsReads = 0
        private set

    /** How many collectors currently observe [kind], whatever the scope. */
    fun observerCount(kind: ResourceKind<*, *>): Int = cacheOf(kind).subscriptionCount.value

    fun <S : KubeObjectSummary> givenCached(kind: ResourceKind<S, *>, items: List<S>) {
        cacheOf(kind).value = items
    }

    fun <S : KubeObjectSummary> givenList(kind: ResourceKind<S, *>, result: Result<List<S>>) {
        listResults[kind] = result
    }

    fun <D : Any> givenDescribe(kind: ResourceKind<*, D>, result: Result<D>) {
        describeResults[kind] = result
    }

    override fun <S : KubeObjectSummary> observe(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
    ): Flow<List<S>> = cacheOf(kind).map { items ->
        when (scope) {
            NamespaceScope.All -> items
            is NamespaceScope.Only -> items.filter { it.namespace == scope.namespace }
        }.map { kind.summaryClass.cast(it) }
    }

    override suspend fun sync(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Result<Unit> {
        val call = SyncCall(clusterId, kind, scope)
        syncCalls += call
        return onSync(call)
    }

    override fun observeLastSynced(clusterId: String?, kind: ResourceKind<*, *>): Flow<Long?> =
        lastSynced

    override suspend fun <S : KubeObjectSummary> list(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
        matchLabels: Map<String, String>,
    ): Result<List<S>> {
        listCalls += ListCall(clusterId, kind, scope, matchLabels)
        return (listResults[kind] ?: Result.Success(emptyList()))
            .map { items -> items.map { kind.summaryClass.cast(it) } }
    }

    override suspend fun <D : Any> describe(
        clusterId: String?,
        kind: ResourceKind<*, D>,
        namespace: String,
        name: String,
    ): Result<D> {
        describeCalls += ObjectCall(clusterId, kind, namespace, name)
        return (describeResults[kind] ?: Result.Error(AppError.NotFound("$name not found")))
            .map { kind.detailsClass.cast(it) }
    }

    override suspend fun delete(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit> {
        deleteCalls += ObjectCall(clusterId, kind, namespace, name)
        return deleteResult
    }

    override suspend fun create(
        clusterId: String?,
        manifest: String,
        formType: ResourceType?,
    ): Result<Unit> {
        createCalls += CreateCall(clusterId, manifest, formType)
        return createResult
    }

    override suspend fun checkCreate(
        clusterId: String?,
        manifest: String,
        formType: ResourceType?,
    ): Result<Unit> = checkResult

    override suspend fun patch(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<Unit> {
        patchCalls += PatchCall(clusterId, kind, namespace, name, mergePatch)
        return patchResult
    }

    private fun cacheOf(kind: ResourceKind<*, *>) =
        cache.getOrPut(kind) { MutableStateFlow(emptyList()) }

    var manifestResult: Result<EditableManifest> = Result.Success(EditableManifest("{}", ""))

    override suspend fun startCronJob(clusterId: String?, namespace: String, name: String): Result<String> =
        startCronJobResult

    override suspend fun editableManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<EditableManifest> = manifestResult

    override suspend fun patchManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        edit: ManifestEdit,
    ): Result<Unit> = onPatchManifest(edit.original)

    /** Answers each manifest save; replace it to vary the answer per call. */
    var onPatchManifest: (EditableManifest) -> Result<Unit> = { patchResult }

    /** Why live updates are interrupted, for every observed list. */
    val liveIssue = MutableStateFlow<String?>(null)

    override fun observeLiveIssue(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Flow<String?> = liveIssue

    var eventsResult: Result<List<K8sEventSummary>> = Result.Success(emptyList())
    var podsResult: Result<List<Pod>> = Result.Success(emptyList())

    override suspend fun events(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<K8sEventSummary>> = eventsResult.also { eventsReads++ }

    override suspend fun namespaceEvents(
        clusterId: String?,
        namespace: String,
    ): Result<List<K8sEventSummary>> = eventsResult

    override suspend fun relatedPods(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<Pod>> = podsResult.also { podsReads++ }
}
