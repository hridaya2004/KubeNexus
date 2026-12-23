package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class LoginToArgoCdUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    suspend operator fun invoke(
        server: ArgoCdServer,
        credentials: ArgoCdCredentials,
    ): Result<Unit> {
        val missing = when {
            server.address.isBlank() -> "Enter the server's address"
            credentials is ArgoCdCredentials.Password && credentials.username.isBlank() -> "Enter a username"
            credentials is ArgoCdCredentials.Password && credentials.password.isEmpty() -> "Enter a password"
            credentials is ArgoCdCredentials.Token && credentials.token.isBlank() -> "Enter a token"
            else -> null
        }
        return if (missing != null) {
            Result.Error(AppError.Validation(missing))
        } else {
            repository.login(server, credentials)
        }
    }
}
