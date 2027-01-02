package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result

/** Marks a saved cluster as active. Screens use [ActiveCluster.switchTo]. */
class SetActiveClusterUseCase(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<Unit> =
        repository.setActiveCluster(clusterId)
}
