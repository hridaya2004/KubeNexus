package dev.hridaya.kubenexus.domain.namespaces

import kotlinx.coroutines.flow.Flow

class ObserveNamespaceFilterUseCase(
    private val repository: NamespaceFilterRepository,
) {
    operator fun invoke(clusterId: String?): Flow<NamespaceFilter> = repository.observe(clusterId)
}
