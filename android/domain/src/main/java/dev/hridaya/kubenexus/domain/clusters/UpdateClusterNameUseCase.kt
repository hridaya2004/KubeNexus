package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result

class UpdateClusterNameUseCase(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String, newName: String): Result<Unit> =
        repository.updateClusterName(clusterId, newName)
}
