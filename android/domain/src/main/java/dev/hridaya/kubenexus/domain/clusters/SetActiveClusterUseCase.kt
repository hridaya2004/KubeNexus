package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Marks a saved cluster as active. Screens use [ActiveCluster.switchTo]. */
class SetActiveClusterUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<Unit> =
        repository.setActiveCluster(clusterId)
}
