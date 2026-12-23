package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class SyncArgoApplicationUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(id: ArgoApplicationId, options: SyncOptions): Result<Unit> =
        repository.sync(id, options)
}
