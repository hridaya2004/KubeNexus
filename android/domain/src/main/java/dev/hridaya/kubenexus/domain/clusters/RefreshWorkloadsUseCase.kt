package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.namespaces.NamespaceRepository
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceRepository

/**
 * Refreshes the cluster overview shown on Home: the namespace list every filter
 * offers, then the pods in [namespace].
 *
 * Namespaces are best-effort. The result is the pod sync's, because a cluster
 * that answers for pods but not namespaces (a namespaced role, say) is still
 * usable.
 */
class RefreshWorkloadsUseCase(
    private val namespaceRepository: NamespaceRepository,
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(clusterId: String?, namespace: String? = null): Result<Unit> {
        namespaceRepository.sync(clusterId)
        return resourceRepository.sync(clusterId, ResourceKinds.Pods, NamespaceScope.of(namespace))
    }
}
