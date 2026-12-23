package dev.hridaya.kubenexus.presentation.argocd.login

enum class LoginMethod(val label: String) {
    Sso("SSO"),
    Password("Password"),
    Token("Token"),
}

data class ArgoCdLoginUiState(
    val address: String = "",
    val skipTlsVerification: Boolean = false,
    val method: LoginMethod = LoginMethod.Sso,
    val username: String = "",
    val password: String = "",
    val token: String = "",
    val isConnecting: Boolean = false,
    val error: String? = null,
)

sealed interface ArgoCdLoginUiAction {
    data class AddressChanged(val address: String) : ArgoCdLoginUiAction
    data class SkipTlsVerificationChanged(val skip: Boolean) : ArgoCdLoginUiAction
    data class SelectMethod(val method: LoginMethod) : ArgoCdLoginUiAction
    data class UsernameChanged(val username: String) : ArgoCdLoginUiAction
    data class PasswordChanged(val password: String) : ArgoCdLoginUiAction
    data class TokenChanged(val token: String) : ArgoCdLoginUiAction
    data object Submit : ArgoCdLoginUiAction

    /** Gives up on a sign-in that is under way, such as one left open in the browser. */
    data object Cancel : ArgoCdLoginUiAction
    data object DismissError : ArgoCdLoginUiAction
}

sealed interface ArgoCdLoginUiEffect {
    data class OpenBrowser(val url: String) : ArgoCdLoginUiEffect
}
