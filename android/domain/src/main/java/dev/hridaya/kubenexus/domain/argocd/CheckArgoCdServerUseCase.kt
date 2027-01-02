package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result

class CheckArgoCdServerUseCase(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(server: ArgoCdServer): Result<ArgoCdServerCheck> =
        if (server.address.isBlank()) {
            Result.Error(AppError.Validation("Enter the server's address"))
        } else {
            repository.checkServer(server)
        }
}
