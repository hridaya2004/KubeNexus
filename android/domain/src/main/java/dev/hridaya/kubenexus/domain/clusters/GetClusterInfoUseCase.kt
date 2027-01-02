package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result

class GetClusterInfoUseCase(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<ClusterInfo> =
        repository.getClusterInfo(clusterId)
}
