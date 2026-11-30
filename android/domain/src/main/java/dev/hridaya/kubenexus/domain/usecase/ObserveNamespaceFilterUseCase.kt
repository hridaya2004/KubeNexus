package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.domain.model.NamespaceFilter
import dev.hridaya.kubenexus.domain.repository.NamespaceFilterRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveNamespaceFilterUseCase @Inject constructor(
    private val repository: NamespaceFilterRepository,
) {
    operator fun invoke(clusterId: String?): Flow<NamespaceFilter> = repository.observe(clusterId)
}
