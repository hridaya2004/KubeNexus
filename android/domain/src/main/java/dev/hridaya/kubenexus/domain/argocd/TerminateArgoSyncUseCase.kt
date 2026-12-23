package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class TerminateArgoSyncUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(id: ArgoApplicationId): Result<Unit> = repository.terminateSync(id)
}
