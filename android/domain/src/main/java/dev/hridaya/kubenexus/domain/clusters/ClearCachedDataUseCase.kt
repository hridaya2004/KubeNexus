package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result

/** Deletes cached cluster data (namespaces, API resources, schemas) while keeping clusters and credentials. */
class ClearCachedDataUseCase(private val repository: ClusterRepository) {
    suspend operator fun invoke(): Result<Unit> = repository.clearCachedData()
}
