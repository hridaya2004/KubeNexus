package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result

class GetArgoResourceDiffUseCase(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(
        id: ArgoApplicationId,
        resource: ManagedResource,
    ): Result<ArgoResourceDiff> = repository.resourceDiff(id, resource)
}
