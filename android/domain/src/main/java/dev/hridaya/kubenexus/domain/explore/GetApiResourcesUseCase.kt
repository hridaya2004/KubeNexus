package dev.hridaya.kubenexus.domain.explore

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow

class GetApiResourcesUseCase(
    private val exploreRepository: ExploreRepository,
) {
    fun getStream(clusterId: String?): Flow<List<ApiResource>> =
        exploreRepository.getApiResourcesStream(clusterId)

    fun getLastRefreshedStream(clusterId: String?): Flow<Long?> =
        exploreRepository.getLastRefreshedStream(clusterId)

    suspend fun refresh(clusterId: String?): Result<List<ApiResource>> =
        exploreRepository.fetchApiResources(clusterId)
}
