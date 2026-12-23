package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class GetArgoApplicationUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(
        id: ArgoApplicationId,
        refresh: ApplicationRefresh? = null,
    ): Result<ArgoApplicationDetails> = repository.application(id, refresh)
}
