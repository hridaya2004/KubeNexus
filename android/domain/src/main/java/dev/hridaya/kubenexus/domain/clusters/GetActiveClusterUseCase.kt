package dev.hridaya.kubenexus.domain.clusters

import kotlinx.coroutines.flow.Flow

/** The saved cluster marked as active. Screens use [ActiveCluster], which also knows its status. */
class GetActiveClusterUseCase(private val repository: ClusterRepository) {
    operator fun invoke(): Flow<Cluster?> = repository.getActiveClusterStream()
}
