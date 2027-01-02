package dev.hridaya.kubenexus.domain.namespaces

class SetShowSystemNamespacesUseCase(
    private val repository: NamespaceFilterRepository,
) {
    suspend operator fun invoke(clusterId: String?, show: Boolean) =
        repository.setShowSystem(clusterId, show)
}
