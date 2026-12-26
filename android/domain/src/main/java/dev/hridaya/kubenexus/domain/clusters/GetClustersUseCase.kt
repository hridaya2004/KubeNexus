package dev.hridaya.kubenexus.domain.clusters

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class GetClustersUseCase @Inject constructor(private val repository: ClusterRepository) {
    operator fun invoke(): Flow<List<Cluster>> = repository.getClustersStream()
}
