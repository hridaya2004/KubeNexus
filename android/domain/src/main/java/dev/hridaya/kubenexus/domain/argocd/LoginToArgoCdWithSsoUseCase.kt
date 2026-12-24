package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class LoginToArgoCdWithSsoUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(
        server: ArgoCdServer,
        openBrowser: (url: String) -> Unit,
        awaitOnScreen: suspend () -> Unit,
    ): Result<Unit> = if (server.address.isBlank()) {
        Result.Error(AppError.Validation("Enter the server's address"))
    } else {
        repository.loginWithSso(server, openBrowser, awaitOnScreen)
    }
}
