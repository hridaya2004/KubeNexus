package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.domain.repository.NamespaceFilterRepository
import javax.inject.Inject

class SetShowSystemNamespacesUseCase @Inject constructor(
    private val repository: NamespaceFilterRepository,
) {
    suspend operator fun invoke(clusterId: String?, show: Boolean) =
        repository.setShowSystem(clusterId, show)
}
