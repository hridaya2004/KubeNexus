package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.domain.repository.NamespaceFilterRepository
import javax.inject.Inject

class SetNamespacePinnedUseCase @Inject constructor(
    private val repository: NamespaceFilterRepository,
) {
    suspend operator fun invoke(clusterId: String?, namespace: String, pinned: Boolean) =
        repository.setPinned(clusterId, namespace, pinned)
}
