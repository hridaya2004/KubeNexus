package dev.hridaya.kubenexus.domain.explore

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceType
import kotlinx.coroutines.flow.Flow

interface ExploreRepository {
    fun getApiResourcesStream(clusterId: String?): Flow<List<ApiResource>>
    fun getLastRefreshedStream(clusterId: String?): Flow<Long?>
    suspend fun fetchApiResources(clusterId: String?): Result<List<ApiResource>>

    suspend fun getCachedExplainedResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String = "",
    ): ResourceExplain?

    suspend fun explainResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String = "",
        forceRefresh: Boolean = false,
    ): Result<ResourceExplain>

    /** Every field an object of [type] can have on this cluster, as deep as they go. */
    suspend fun resourceSchema(clusterId: String?, type: ResourceType): Result<SchemaNode>
}
