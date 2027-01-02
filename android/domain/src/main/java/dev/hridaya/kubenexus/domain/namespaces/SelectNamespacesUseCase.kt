package dev.hridaya.kubenexus.domain.namespaces

/** Limits the cluster's lists to some namespaces; an empty set selects every namespace. */
class SelectNamespacesUseCase(
    private val repository: NamespaceFilterRepository,
) {
    operator fun invoke(clusterId: String?, namespaces: Set<String>) =
        repository.select(clusterId, namespaces)
}
