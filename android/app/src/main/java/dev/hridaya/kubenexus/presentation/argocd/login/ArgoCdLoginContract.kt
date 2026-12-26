package dev.hridaya.kubenexus.presentation.argocd.login

import androidx.annotation.StringRes
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions

enum class LoginMethod(@param:StringRes val label: Int) {
    Sso(R.string.argocd_sso),
    Password(R.string.argocd_password),
    Token(R.string.argocd_token),
}

data class ArgoCdLoginUiState(
    val address: String = "",
    /** The certificate the user accepted for [address], by its fingerprint. */
    val trustedCertificate: String? = null,
    /** One the user is being asked about. */
    val untrustedCertificate: String? = null,
    /** What the server offers, or null until it has been asked. */
    val options: ArgoCdSignInOptions? = null,
    val method: LoginMethod = LoginMethod.Sso,
    val username: String = "",
    val password: String = "",
    val token: String = "",
    val isConnecting: Boolean = false,
    val error: String? = null,
) {
    val methods: List<LoginMethod>
        get() = LoginMethod.entries.filter {
            when (it) {
                LoginMethod.Sso -> options?.ssoLabel != null
                LoginMethod.Password -> options?.hasPassword == true
                LoginMethod.Token -> options != null
            }
        }
}

sealed interface ArgoCdLoginUiAction {
    data class AddressChanged(val address: String) : ArgoCdLoginUiAction
    data object TrustCertificate : ArgoCdLoginUiAction
    data object DismissCertificate : ArgoCdLoginUiAction
    data class SelectMethod(val method: LoginMethod) : ArgoCdLoginUiAction
    data class UsernameChanged(val username: String) : ArgoCdLoginUiAction
    data class PasswordChanged(val password: String) : ArgoCdLoginUiAction
    data class TokenChanged(val token: String) : ArgoCdLoginUiAction

    /** Checks the server and how to sign in to it, and once that is known signs in. */
    data object Submit : ArgoCdLoginUiAction

    /** Gives up on a sign-in that is under way, such as one left open in the browser. */
    data object Cancel : ArgoCdLoginUiAction
    data object DismissError : ArgoCdLoginUiAction

    /** The screen came into view or left it, for example because the browser opened. */
    data class VisibilityChanged(val isVisible: Boolean) : ArgoCdLoginUiAction
}

sealed interface ArgoCdLoginUiEffect {
    data class OpenBrowser(val url: String) : ArgoCdLoginUiEffect
}
