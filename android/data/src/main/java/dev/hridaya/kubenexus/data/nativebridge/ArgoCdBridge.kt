package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServerCheck

/** A server and the token to call it with. */
internal class ArgoCdAccount(val server: ArgoCdServer, val token: String)

/** A sign-in that goes on in a browser. Close it when done, which also ends [awaitAnswer]. */
internal interface ArgoCdSsoLogin : AutoCloseable {
    /** The page to open. */
    val url: String

    /** Blocks until the user is done in the browser, and fails after five minutes. */
    fun awaitAnswer(): Result<Unit>

    /** Finishes the sign-in after [awaitAnswer]. Needs the network, so the app must be on screen. */
    fun token(): Result<String>
}

/**
 * The Argo CD part of kubenexus.aar. Applications cross as the JSON of Argo CD's own API.
 *
 * As with [KubeNexusNativeBridge], no native type crosses this seam, so callers can be tested.
 */
internal interface ArgoCdBridge {

    /** Whether the server can be trusted and, if so, the sign-ins it offers. */
    fun checkServer(server: ArgoCdServer): Result<ArgoCdServerCheck>

    /** Exchanges a password for a token. */
    fun login(server: ArgoCdServer, username: String, password: String): Result<String>

    fun startSsoLogin(server: ArgoCdServer): Result<ArgoCdSsoLogin>

    /** The user the account's token belongs to; fails when the server does not accept it. */
    fun username(account: ArgoCdAccount): Result<String>

    /** The server's version and the user's issuer and groups. */
    fun accountInfo(account: ArgoCdAccount): Result<String>

    /** Has the server revoke the account's token. */
    fun revokeToken(account: ArgoCdAccount): Result<Unit>

    /** An ApplicationList whose items lack their resources and history. */
    fun listApplications(account: ArgoCdAccount): Result<String>

    /** One Application. [refresh] is "normal", "hard" or empty for neither. */
    fun getApplication(
        account: ArgoCdAccount,
        namespace: String,
        name: String,
        refresh: String,
    ): Result<String>

    fun sync(
        account: ArgoCdAccount,
        namespace: String,
        name: String,
        prune: Boolean,
        dryRun: Boolean,
        force: Boolean,
    ): Result<Unit>

    fun rollback(
        account: ArgoCdAccount,
        namespace: String,
        name: String,
        historyId: Long,
    ): Result<Unit>

    fun terminateOperation(account: ArgoCdAccount, namespace: String, name: String): Result<Unit>

    /** The ResourceDiff of one object the application manages. */
    fun resourceDiff(
        account: ArgoCdAccount,
        appNamespace: String,
        appName: String,
        group: String,
        kind: String,
        namespace: String,
        name: String,
    ): Result<String>
}
