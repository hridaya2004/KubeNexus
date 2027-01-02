package dev.hridaya.kubenexus.domain.explore

import dev.hridaya.kubenexus.core.common.result.Result

class ExplainResourceUseCase(
    private val exploreRepository: ExploreRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
        forceRefresh: Boolean = false,
    ): Result<ResourceExplain> =
        exploreRepository.explainResource(clusterId, resourceOrKind, groupVersion, forceRefresh)

    suspend fun getCached(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
    ): ResourceExplain? =
        exploreRepository.getCachedExplainedResource(clusterId, resourceOrKind, groupVersion)
}
