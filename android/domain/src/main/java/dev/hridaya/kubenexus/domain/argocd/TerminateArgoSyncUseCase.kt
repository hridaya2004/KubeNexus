package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result

class TerminateArgoSyncUseCase(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(id: ArgoApplicationId): Result<Unit> = repository.terminateSync(id)
}
