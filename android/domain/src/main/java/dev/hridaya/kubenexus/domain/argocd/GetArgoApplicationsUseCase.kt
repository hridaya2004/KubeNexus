package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class GetArgoApplicationsUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(): Result<List<ArgoApplication>> = repository.applications()
}
