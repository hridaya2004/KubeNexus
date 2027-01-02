package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result

/** Tries to connect to a saved cluster. Screens use [ActiveCluster.test]. */
class TestClusterConnectionUseCase(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<String> =
        repository.testClusterById(clusterId)
}
