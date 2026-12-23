package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class RollbackArgoApplicationUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(id: ArgoApplicationId, historyId: Long): Result<Unit> =
        repository.rollback(id, historyId)
}
