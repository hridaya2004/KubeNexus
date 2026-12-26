package dev.hridaya.kubenexus.domain.clusters

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** The saved cluster marked as active. Screens use [ActiveCluster], which also knows its status. */
class GetActiveClusterUseCase @Inject constructor(private val repository: ClusterRepository) {
    operator fun invoke(): Flow<Cluster?> = repository.getActiveClusterStream()
}
