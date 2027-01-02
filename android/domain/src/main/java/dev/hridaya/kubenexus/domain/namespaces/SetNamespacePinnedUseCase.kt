package dev.hridaya.kubenexus.domain.namespaces

class SetNamespacePinnedUseCase(
    private val repository: NamespaceFilterRepository,
) {
    suspend operator fun invoke(clusterId: String?, namespace: String, pinned: Boolean) =
        repository.setPinned(clusterId, namespace, pinned)
}
