package dev.hridaya.kubenexus.domain.testing

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.explore.APIResource
import dev.hridaya.kubenexus.domain.explore.ExploreRepository
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.domain.resources.ResourceType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Serves [resources] both as the cached list and as what the next fetch finds, and explains
 * any resource. Counts fetches and explains; set a gate or a result to change the answer.
 */
class FakeExploreRepository(private var resources: List<APIResource> = emptyList()) :
    ExploreRepository {

    private val cached = MutableStateFlow(resources)
    val lastRefreshedFlow = MutableStateFlow<Long?>(1_700_000_000_000L)

    /** When set, fetches wait for it, like a slow API server. */
    var fetchGate: CompletableDeferred<Unit>? = null

    /** When set, fetches return this list without touching the cached one. */
    var fetchResultOverride: List<APIResource>? = null
    var cachedExplain: ResourceExplain? = null

    /** When set, [explainResource] returns it instead of a made-up explanation. */
    var explainResult: Result<ResourceExplain>? = null
    var schemaResult: Result<SchemaNode> = Result.Success(SchemaNode(SchemaType.OBJECT))
    var fetchCount = 0
        private set
    var explainCount = 0
        private set

    fun setResources(list: List<APIResource>) {
        resources = list
        cached.value = list
    }

    override fun getAPIResourcesStream(clusterId: String?): Flow<List<APIResource>> =
        cached.asStateFlow()

    override fun getLastRefreshedStream(clusterId: String?): Flow<Long?> =
        lastRefreshedFlow.asStateFlow()

    override suspend fun fetchAPIResources(clusterId: String?): Result<List<APIResource>> {
        fetchCount++
        fetchGate?.await()
        fetchResultOverride?.let { return Result.Success(it) }
        cached.value = resources
        lastRefreshedFlow.value = System.currentTimeMillis()
        return Result.Success(resources)
    }

    override suspend fun resourceSchema(
        clusterId: String?,
        type: ResourceType,
    ): Result<SchemaNode> = schemaResult

    override suspend fun getCachedExplainedResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
    ): ResourceExplain? = cachedExplain

    override suspend fun explainResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
        forceRefresh: Boolean,
    ): Result<ResourceExplain> {
        explainCount++
        explainResult?.let { return it }
        return Result.Success(
            ResourceExplain(
                kind = resources.find { it.name.equals(resourceOrKind, ignoreCase = true) }?.kind
                    ?: resourceOrKind.replaceFirstChar { it.uppercase() },
                groupVersion = groupVersion.ifEmpty { "v1" },
                description = "Mock explanation for $resourceOrKind",
                fields = listOf(
                    ResourceField("metadata", "ObjectMeta", "Standard metadata", required = false),
                    ResourceField("spec", "object", "Specification of behavior", required = true),
                ),
                lastUpdated = 0,
            ),
        )
    }
}
