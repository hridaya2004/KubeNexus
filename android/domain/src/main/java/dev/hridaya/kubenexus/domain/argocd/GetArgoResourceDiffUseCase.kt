package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class GetArgoResourceDiffUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(
        id: ArgoApplicationId,
        resource: ManagedResource,
    ): Result<ArgoResourceDiff> = repository.resourceDiff(id, resource)
}
