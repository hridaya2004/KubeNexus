package dev.hridaya.kubenexus.domain.argocd

/** Where an Argo CD server is reached, always over HTTPS. */
data class ArgoCdServer(
    /** As the user typed it, with or without a scheme. */
    val address: String,
    /** The SHA-256 fingerprint of a certificate no authority signed, once the user has accepted it. */
    val trustedCertificate: String? = null,
)

/** The server last signed in to. Its token never leaves the data layer. */
data class ArgoCdSession(
    val server: ArgoCdServer,
    val username: String,
    /** False once the server stopped accepting the sign-in, which then has to be repeated. */
    val isSignedIn: Boolean,
)

/** What the server says about itself and the user who is signed in. */
data class ArgoCdAccountInfo(
    val serverVersion: String,
    /** The identity provider that vouched for the user, or null for a local account. */
    val identityProvider: String?,
    val groups: List<String>,
)

/** What came of asking a server how to sign in. */
sealed interface ArgoCdServerCheck

/** Nothing vouches for the server, so the user has to say whether [fingerprint] is its own. */
data class ArgoCdUntrustedCertificate(val fingerprint: String) : ArgoCdServerCheck

/** The sign-ins a server offers. A token is always accepted, so it is not listed. */
data class ArgoCdSignInOptions(
    /** What the server calls its single sign-on, such as "Log in via Pocket ID"; null without one. */
    val ssoLabel: String?,
    /** The server names no sign-in client for apps, and the one of its web page may refuse them. */
    val isSsoForWebOnly: Boolean,
    /** Whether local accounts may sign in. */
    val hasPassword: Boolean,
) : ArgoCdServerCheck

sealed interface ArgoCdCredentials {
    /** A local account of the server. */
    data class Password(val username: String, val password: String) : ArgoCdCredentials

    /** A token made for an account. Signing out forgets it but does not revoke it. */
    data class Token(val token: String) : ArgoCdCredentials
}
