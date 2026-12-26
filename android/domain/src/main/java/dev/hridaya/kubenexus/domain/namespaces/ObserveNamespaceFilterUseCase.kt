package dev.hridaya.kubenexus.domain.namespaces

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveNamespaceFilterUseCase @Inject constructor(
    private val repository: NamespaceFilterRepository,
) {
    operator fun invoke(clusterId: String?): Flow<NamespaceFilter> = repository.observe(clusterId)
}
