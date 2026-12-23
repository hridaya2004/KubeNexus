package dev.hridaya.kubenexus.domain.argocd

/** Where an Argo CD server is reached, always over HTTPS. */
data class ArgoCdServer(
    /** As the user typed it, with or without a scheme. */
    val address: String,
    /** For a server with a certificate no authority signed, as a fresh installation has. */
    val skipTlsVerification: Boolean = false,
)

/** The server last signed in to. Its token never leaves the data layer. */
data class ArgoCdSession(
    val server: ArgoCdServer,
    val username: String,
    /** False once the server stopped accepting the sign-in, which then has to be repeated. */
    val isSignedIn: Boolean,
)

sealed interface ArgoCdCredentials {
    /** A local account of the server. */
    data class Password(val username: String, val password: String) : ArgoCdCredentials

    /** A token made for an account. Signing out forgets it but does not revoke it. */
    data class Token(val token: String) : ArgoCdCredentials
}
