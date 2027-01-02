package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result

class LogoutOfArgoCdUseCase(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(): Result<Unit> = repository.logout()
}
