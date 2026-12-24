package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class GetArgoCdAccountInfoUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(): Result<ArgoCdAccountInfo> = repository.accountInfo()
}
