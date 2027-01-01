package dev.hridaya.kubenexus.data.resources

import android.util.Log
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.core.common.result.onSuccess
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.WatchHandle
import dev.hridaya.kubenexus.data.nativebridge.WatchListener
import dev.hridaya.kubenexus.data.resources.codec.toEventSummary
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.EventListDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.data.source.remote.dto.K8sListDto
import dev.hridaya.kubenexus.data.source.remote.dto.MetadataOnlyDto
import dev.hridaya.kubenexus.data.source.remote.dto.ObjectMetaDto
import dev.hridaya.kubenexus.domain.resources.EditableManifest
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import dev.hridaya.kubenexus.domain.resources.ResourceType
import dev.hridaya.kubenexus.domain.resources.podIntermediates
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The single [ResourceRepository] implementation for every kind.
 *
 * Per-kind knowledge lives in the [ResourceCodec]s held by [codecs]; this class
 * only moves JSON between the bridge and those codecs. Nothing about a resource
 * is stored: [observe] lists and then watches the cluster, see [LiveListFollower].
 */
internal class ResourceRepositoryImpl @Inject constructor(
    private val clusterCalls: ClusterCallRunner,
    private val nativeBridge: KubeNexusNativeBridge,
    private val codecs: ResourceCodecRegistry,
    private val dispatcherProvider: DispatcherProvider,
) : ResourceRepository {

    /** Lists handed to [observe]rs by [sync], so a manual refresh also refreshes what is on screen. */
    private val synced = MutableSharedFlow<SyncedList>(extraBufferCapacity = SYNCED_BUFFER)
    private val lastSynced = MutableStateFlow<Map<String, Long>>(emptyMap())

    /** Why the live list of each observed [ListKey] is interrupted; a key is absent while it is flowing. */
    private val liveIssues = MutableStateFlow<Map<ListKey, String>>(emptyMap())

    override fun <S : KubeObjectSummary> observe(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
    ): Flow<List<S>> {
        if (clusterId == null) return flowOf(emptyList())
        val namespace = scope.namespaceFor(kind.type)
        val key = ListKey(clusterId, kind.type, namespace.orEmpty())
        return channelFlow {
            LiveListFollower(
                codec = codecFor(kind),
                list = { listLive(clusterId, kind, namespace) },
                startWatch = { resourceVersion, listener ->
                    watch(clusterId, kind.type, namespace, resourceVersion, listener)
                },
                adopted = synced.filter { it.key == key }.map { it.list.typed(kind.summaryClass) },
                onListed = { stampSynced(clusterId, kind.type) },
                onIssue = { issue ->
                    liveIssues.update { if (issue == null) it - key else it + (key to issue) }
                },
            ).run { send(it) }
        }
            .onCompletion { liveIssues.update { issues -> issues - key } }
            .distinctUntilChanged()
            .flowOn(dispatcherProvider.io)
    }

    private fun <S : KubeObjectSummary, D : Any> codecFor(kind: ResourceKind<S, D>) =
        TypedCodec(kind, codecs.codecFor(kind))

    override fun observeLiveIssue(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Flow<String?> {
        if (clusterId == null) return flowOf(null)
        val key = ListKey(clusterId, kind.type, scope.namespaceFor(kind.type).orEmpty())
        return liveIssues.map { it[key] }.distinctUntilChanged()
    }

    override suspend fun sync(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Result<Unit> {
        val namespace = scope.namespaceFor(kind.type)
        return listLive(clusterId, kind, namespace)
            .onSuccess { list ->
                stampSynced(clusterId.orEmpty(), kind.type)
                synced.tryEmit(
                    SyncedList(
                        ListKey(
                            clusterId.orEmpty(),
                            kind.type,
                            namespace.orEmpty(),
                        ),
                        list,
                    ),
                )
            }
            .map { }
    }

    override fun observeLastSynced(clusterId: String?, kind: ResourceKind<*, *>): Flow<Long?> {
        if (clusterId == null) return flowOf(null)
        val key = syncKey(clusterId, kind.type)
        return lastSynced.map { it[key] }.distinctUntilChanged()
    }

    private suspend fun <S : KubeObjectSummary> listLive(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        namespace: String?,
    ): Result<LiveList<S>> =
        clusterCalls.run(clusterId, "Failed to sync ${kind.type.plural}") { cluster ->
            nativeBridge.listResources(cluster.kubeconfig, kind.type, namespace.orEmpty())
                .map { listJson -> codecFor(kind).decodeList(listJson) }
        }

    private suspend fun watch(
        clusterId: String,
        type: ResourceType,
        namespace: String?,
        resourceVersion: String,
        listener: WatchListener,
    ): Result<WatchHandle> =
        clusterCalls.run(clusterId, "Failed to watch ${type.plural}") { cluster ->
            nativeBridge.watchResources(
                cluster.kubeconfig,
                type,
                namespace.orEmpty(),
                resourceVersion,
                listener,
            )
        }

    private fun stampSynced(clusterId: String, type: ResourceType) {
        val now = System.currentTimeMillis()
        lastSynced.update { it + (syncKey(clusterId, type) to now) }
    }

    override suspend fun <S : KubeObjectSummary> list(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
        matchLabels: Map<String, String>,
    ): Result<List<S>> =
        clusterCalls.run(clusterId, "Failed to list ${kind.type.plural}") { cluster ->
            val namespace = scope.namespaceFor(kind.type).orEmpty()
            nativeBridge.listResources(cluster.kubeconfig, kind.type, namespace, labelSelector(matchLabels))
                .map { listJson -> codecFor(kind).decodeSummaries(listJson) }
        }

    override suspend fun <D : Any> describe(
        clusterId: String?,
        kind: ResourceKind<*, D>,
        namespace: String,
        name: String,
    ): Result<D> =
        clusterCalls.run(clusterId, "Failed to describe ${kind.type.kind} '$name'") { cluster ->
            val codec = codecFor(kind)
            nativeBridge.getResource(cluster.kubeconfig, kind.type, namespace, name)
                .orSayGone(kind.type, name)
                .map { objectJson ->
                    val events = if (codec.showsEvents) {
                        eventsFor(cluster.kubeconfig, kind.type, namespace, name)
                    } else {
                        emptyList()
                    }
                    codec.toDetails(objectJson, events)
                }
        }

    private fun Result<String>.orSayGone(type: ResourceType, name: String): Result<String> =
        if (exceptionOrNull() is AppError.NotFound) {
            Result.Error(AppError.NotFound("${type.kind} \"$name\" is no longer on the cluster."))
        } else {
            this
        }

    override suspend fun events(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<K8sEventSummary>> =
        clusterCalls.run(clusterId, "Failed to load events") { cluster ->
            nativeBridge.listEvents(cluster.kubeconfig, namespace, type.kind, name)
                // The server matches on kind and name alone, which another API group may share.
                .map { json -> newestEvents(json) { it.involvedObject.group == type.group } }
        }

    override suspend fun namespaceEvents(
        clusterId: String?,
        namespace: String,
    ): Result<List<K8sEventSummary>> =
        clusterCalls.run(clusterId, "Failed to load events") { cluster ->
            nativeBridge.listResources(cluster.kubeconfig, ResourceKinds.Events.type, namespace)
                .map { json -> newestEvents(json) { true }.take(MAX_NAMESPACE_EVENTS) }
        }

    override suspend fun relatedPods(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<Pod>> =
        clusterCalls.run(clusterId, "Failed to find the pods of ${type.kind} '$name'") { cluster ->
            nativeBridge.getResource(cluster.kubeconfig, type, namespace, name).flatMap { target ->
                podsOf(cluster.kubeconfig, type, namespace, target).flatMap { own ->
                    referencedPods(cluster.kubeconfig, namespace, target)
                        .map { referenced -> (own + referenced).distinctBy { it.id } }
                }
            }
        }

    private fun selectedPods(
        kubeconfig: String,
        namespace: String,
        service: String,
    ): Result<List<Pod>> {
        val spec = K8sJson.parseToJsonElement(service).jsonObject["spec"] as? JsonObject
        val selector = (spec?.get("selector") as? JsonObject).orEmpty()
        // An empty selector would match every pod, while such a Service selects none.
        if (selector.isEmpty()) return Result.Success(emptyList())
        val labels = selector.mapValues { it.value.jsonPrimitive.content }
        return nativeBridge
            .listResources(kubeconfig, ResourceKinds.Pods.type, namespace, labelSelector(labels))
            .map { codecFor(ResourceKinds.Pods).decodeSummaries(it) }
    }

    private fun podsOf(
        kubeconfig: String,
        type: ResourceType,
        namespace: String,
        target: String,
    ): Result<List<Pod>> = if (type == ResourceKinds.Services.type) {
        selectedPods(kubeconfig, namespace, target)
    } else {
        ownedPods(kubeconfig, type, namespace, target)
    }

    /**
     * The pods of what [target] refers to, for an object such as a route that owns none itself. What
     * it refers to may not exist, but any other failure fails the whole, as in [ownedPods].
     */
    private fun referencedPods(
        kubeconfig: String,
        namespace: String,
        target: String,
    ): Result<List<Pod>> {
        val pods = podReferences(target, namespace).flatMap { reference ->
            val found = nativeBridge
                .getResource(kubeconfig, reference.type, reference.namespace, reference.name)
                .flatMap { podsOf(kubeconfig, reference.type, reference.namespace, it) }
            when {
                found is Result.Success -> found.data
                found.exceptionOrNull() is AppError.NotFound -> emptyList()
                else -> return found
            }
        }
        return Result.Success(pods)
    }

    /** Any list that fails fails the whole, since a partial answer would look complete. */
    private fun ownedPods(
        kubeconfig: String,
        type: ResourceType,
        namespace: String,
        target: String,
    ): Result<List<Pod>> {
        val intermediates = type.podIntermediates ?: return Result.Success(emptyList())
        val uid = K8sJson.decodeFromString(MetadataOnlyDto.serializer(), target).metadata.uid
            ?: return Result.Success(emptyList())
        val between = intermediates.flatMap { kind ->
            when (val list = nativeBridge.listResources(kubeconfig, kind, namespace)) {
                is Result.Success -> metadataOf(list.data)
                is Result.Error -> return list
            }
        }
        val owners = mutableSetOf(uid)
        // Repeated because an owner may be listed after what it owns.
        do {
            val found = between.filter { it.isOwnedBy(owners) }.mapNotNull { it.uid }
        } while (owners.addAll(found))

        return nativeBridge.listResources(kubeconfig, ResourceKinds.Pods.type, namespace)
            .map { json ->
                val names = metadataOf(json).filter { it.isOwnedBy(owners) }
                    .mapTo(mutableSetOf()) { it.name }
                codecFor(ResourceKinds.Pods).decodeSummaries(json)
                    .filter { it.name in names }
            }
    }

    private fun metadataOf(listJson: String): List<ObjectMetaDto> =
        K8sJson.decodeFromString(K8sListDto.serializer(MetadataOnlyDto.serializer()), listJson)
            .items.map { it.metadata }

    private fun ObjectMetaDto.isOwnedBy(owners: Set<String>) =
        ownerReferences.any { it.uid in owners }

    private fun newestEvents(listJson: String, keep: (EventDto) -> Boolean): List<K8sEventSummary> =
        K8sJson.decodeFromString(EventListDto.serializer(), listJson).items
            .filter(keep)
            .map { it.toEventSummary() }
            .sortedByDescending { it.lastTimestampMillis ?: 0 }

    override suspend fun delete(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to delete ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.deleteResource(cluster.kubeconfig, kind.type, namespace, name)
        }

    override suspend fun patch(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to update ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.patchResource(cluster.kubeconfig, kind.type, namespace, name, mergePatch)
                .map { }
        }

    override suspend fun startCronJob(clusterId: String?, namespace: String, name: String): Result<String> =
        clusterCalls.run(clusterId, "Failed to run CronJob '$name'") { cluster ->
            // The controller names its Jobs in the same form, so the name stays within the limit.
            val jobName = "$name-${Instant.now().epochSecond}"
            nativeBridge.getResource(cluster.kubeconfig, ResourceKinds.CronJobs.type, namespace, name)
                .flatMap { json ->
                    jobOfCronJob(json, jobName)
                        ?.let { nativeBridge.createResource(cluster.kubeconfig, ResourceKinds.Jobs.type, it) }
                        ?: Result.Error(AppError.Unknown("Could not read the object the cluster returned"))
                }
                .map { jobName }
        }

    override suspend fun editableManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<EditableManifest> {
        if ((kind as? GenericKind)?.isSensitive == true) {
            return Result.Error(AppError.Validation("${kind.type.kind} values can only be edited as entries"))
        }
        return clusterCalls.run(clusterId, "Failed to read ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.getResource(cluster.kubeconfig, kind.type, namespace, name)
                .flatMap { ManifestEditing.editable(it) }
        }
    }

    override suspend fun patchManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        original: EditableManifest,
        editedText: String,
    ): Result<Unit> = when (val patch = ManifestEditing.patch(original, editedText)) {
        is Result.Error -> patch
        is Result.Success -> patch.data?.let { patch(clusterId, kind, namespace, name, it) }
            ?: Result.Success(Unit)
    }

    override suspend fun create(
        clusterId: String?,
        manifest: String,
        formType: ResourceType?,
    ): Result<Unit> =
        withTypedDocuments(manifest, formType) { documents ->
            clusterCalls.run(clusterId, "Failed to create resources") { cluster ->
                for ((index, pair) in documents.withIndex()) {
                    val (document, type) = pair
                    val created =
                        nativeBridge.createResource(cluster.kubeconfig, type, document.text)
                    if (created is Result.Error && index > 0) {
                        return@run Result.Error(
                            AppError.Unknown(
                                "Created ${documents.take(index).joinToString { it.first.label }}, " +
                                    "but ${document.label} failed: ${created.error.message}",
                            ),
                        )
                    }
                    if (created is Result.Error) return@run created
                }
                Result.Success(Unit)
            }
        }

    override suspend fun checkCreate(
        clusterId: String?,
        manifest: String,
        formType: ResourceType?,
    ): Result<Unit> =
        withTypedDocuments(manifest, formType) { documents ->
            clusterCalls.run(clusterId, "Failed to check the manifest") { cluster ->
                documents.firstNotNullOfOrNull { (document, type) ->
                    nativeBridge.checkResource(cluster.kubeconfig, type, document.text) as? Result.Error
                } ?: Result.Success(Unit)
            }
        }

    /** Hands [use] each document of [manifest] with the resource it is one of. */
    private suspend fun withTypedDocuments(
        manifest: String,
        formType: ResourceType?,
        use: suspend (List<Pair<ManifestDocument, ResourceType>>) -> Result<Unit>,
    ): Result<Unit> = ManifestParser.parse(manifest).flatMap { documents ->
        use(
            documents.map { document ->
                val type = codecs.typeOf(document.apiVersion, document.kind)
                    ?: formType?.takeIf {
                        it.apiVersion == document.apiVersion && it.kind == document.kind
                    }
                    ?: return@flatMap Result.Error(
                        AppError.Validation("Creating '${document.kind}' (${document.apiVersion}) is not supported"),
                    )
                document to type
            },
        )
    }

    /**
     * Events are a separate, field-selected list. Failing to load them must not
     * lose the object itself, which is the primary payload, so it returns null.
     */
    private fun eventsFor(
        kubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
    ): List<EventDto>? =
        when (val events = nativeBridge.listEvents(kubeconfig, namespace, type.kind, name)) {
            is Result.Success -> try {
                K8sJson.decodeFromString(EventListDto.serializer(), events.data).items
                    // The server does not order them; RFC 3339 times sort as text.
                    .sortedByDescending {
                        it.lastTimestamp ?: it.eventTime ?: it.firstTimestamp ?: ""
                    }
            } catch (e: SerializationException) {
                Log.w(
                    TAG,
                    "Unreadable events for ${type.kind} '$name': ${LogSanitizer.sanitize(e.message)}",
                )
                null
            }

            is Result.Error -> {
                Log.w(
                    TAG,
                    "Failed to load events for ${type.kind} '$name': ${LogSanitizer.sanitize(events.error.message)}",
                )
                null
            }
        }

    /** As the API server takes it: "app=web,tier=frontend". */
    private fun labelSelector(labels: Map<String, String>): String =
        labels.entries.joinToString(",") { (key, value) -> "$key=$value" }

    /** The namespace to list, or null for every namespace (always so for cluster-scoped types). */
    private fun NamespaceScope.namespaceFor(type: ResourceType): String? = when {
        !type.isNamespaced -> null
        this is NamespaceScope.Only -> namespace
        else -> null
    }

    private fun syncKey(clusterId: String, type: ResourceType): String = "${clusterId}_${type.key}"

    private data class ListKey(val clusterId: String, val type: ResourceType, val namespace: String)

    private class SyncedList(val key: ListKey, val list: LiveList<*>)

    private companion object {
        const val MAX_NAMESPACE_EVENTS = 200

        const val TAG = "$APP_LOG_TAG_PREFIX/ResourceRepositoryImpl"
        const val SYNCED_BUFFER = 16
    }
}
