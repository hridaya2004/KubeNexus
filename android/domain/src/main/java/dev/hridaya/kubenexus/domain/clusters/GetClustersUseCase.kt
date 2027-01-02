package dev.hridaya.kubenexus.domain.clusters

import kotlinx.coroutines.flow.Flow

class GetClustersUseCase(private val repository: ClusterRepository) {
    operator fun invoke(): Flow<List<Cluster>> = repository.getClustersStream()
}
