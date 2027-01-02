package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result

class SyncArgoApplicationUseCase(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(id: ArgoApplicationId, options: SyncOptions): Result<Unit> =
        repository.sync(id, options)
}
