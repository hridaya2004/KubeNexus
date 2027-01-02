package dev.hridaya.kubenexus.domain.resources

import kotlinx.coroutines.flow.Flow

/** Why a list being observed has stopped following the cluster, or null while it is current. */
class ObserveLiveIssueUseCase(
    private val resourceRepository: ResourceRepository,
) {
    operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Flow<String?> = resourceRepository.observeLiveIssue(clusterId, kind, scope)
}
