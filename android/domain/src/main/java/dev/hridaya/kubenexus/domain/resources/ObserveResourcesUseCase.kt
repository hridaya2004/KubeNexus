package dev.hridaya.kubenexus.domain.resources

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/**
 * Observes the live list of one resource kind: emits once the cluster has been
 * listed, then again on every change the cluster reports. Collect it only while
 * the list is on screen, since each collector holds a watch open.
 */
class ObserveResourcesUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    operator fun <S : KubeObjectSummary> invoke(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
    ): Flow<List<S>> = resourceRepository.observe(clusterId, kind, scope)
}
