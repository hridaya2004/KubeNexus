package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result

class GetArgoCdAccountInfoUseCase(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(): Result<ArgoCdAccountInfo> = repository.accountInfo()
}
