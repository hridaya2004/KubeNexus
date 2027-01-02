package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** Lists one resource kind now, refreshing what [ObserveResourcesUseCase] shows and reporting failure. */
class SyncResourcesUseCase(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        scope: NamespaceScope,
    ): Result<Unit> = resourceRepository.sync(clusterId, kind, scope)
}
