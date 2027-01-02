package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result

class DeleteClusterUseCase(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<Unit> =
        repository.deleteCluster(clusterId)
}
