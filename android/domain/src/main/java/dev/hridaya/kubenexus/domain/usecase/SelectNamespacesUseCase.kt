package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.domain.repository.NamespaceFilterRepository
import javax.inject.Inject

/** Limits the cluster's lists to [namespaces]; an empty set selects every namespace. */
class SelectNamespacesUseCase @Inject constructor(
    private val repository: NamespaceFilterRepository,
) {
    operator fun invoke(clusterId: String?, namespaces: Set<String>) =
        repository.select(clusterId, namespaces)
}
