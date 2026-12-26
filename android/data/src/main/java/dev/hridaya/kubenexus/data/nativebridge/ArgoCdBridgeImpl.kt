package dev.hridaya.kubenexus.data.nativebridge

import android.content.Context
import argocd.Argocd
import argocd.Client
import argocd.SSOLogin
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServerCheck
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions
import dev.hridaya.kubenexus.domain.argocd.ArgoCdUntrustedCertificate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ArgoCdBridgeImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ArgoCdBridge {

    /** The library talks to itself over a socket file, which it can only create here. */
    private val initialized: Unit by lazy { Argocd.setTempDir(context.cacheDir.path) }

    private inline fun <T> argoCatching(errorMsg: String, call: () -> T): Result<T> =
        nativeResult(TAG, errorMsg, { Argocd.errorReason(it) }) {
            initialized
            call()
        }.withReadableConnectionError()

    private fun clientFor(account: ArgoCdAccount): Client = Argocd.newClient(
        account.server.address,
        account.token,
        account.server.trustedCertificate.orEmpty(),
    )

    override fun checkServer(server: ArgoCdServer): Result<ArgoCdServerCheck> =
        argoCatching("Failed to reach Argo CD") {
            val options = Argocd.readSignInOptions(server.address, server.trustedCertificate.orEmpty())
            if (options.untrustedCertificate.isNotEmpty()) {
                ArgoCdUntrustedCertificate(options.untrustedCertificate)
            } else {
                ArgoCdSignInOptions(
                    ssoLabel = options.ssoLabel.ifEmpty { null },
                    isSsoForWebOnly = options.ssoForWebOnly,
                    hasPassword = options.password,
                )
            }
        }

    override fun login(server: ArgoCdServer, username: String, password: String): Result<String> =
        argoCatching("Failed to sign in to Argo CD") {
            Argocd.login(server.address, username, password, server.trustedCertificate.orEmpty())
        }

    override fun startSsoLogin(server: ArgoCdServer): Result<ArgoCdSsoLogin> =
        argoCatching("Failed to start signing in to Argo CD") {
            NativeSsoLogin(Argocd.startSSOLogin(server.address, server.trustedCertificate.orEmpty()))
        }

    override fun username(account: ArgoCdAccount): Result<String> =
        argoCatching("Failed to read the Argo CD account") { clientFor(account).username() }

    override fun accountInfo(account: ArgoCdAccount): Result<String> =
        argoCatching("Failed to read the Argo CD account") { clientFor(account).accountJSON() }

    override fun revokeToken(account: ArgoCdAccount): Result<Unit> =
        argoCatching("Failed to sign out of Argo CD") { clientFor(account).logout() }

    override fun listApplications(account: ArgoCdAccount): Result<String> =
        argoCatching("Failed to list applications") { clientFor(account).listApplicationsJSON() }

    override fun getApplication(
        account: ArgoCdAccount,
        namespace: String,
        name: String,
        refresh: String,
    ): Result<String> = argoCatching("Failed to read application '$name'") {
        clientFor(account).getApplicationJSON(namespace, name, refresh)
    }

    override fun sync(
        account: ArgoCdAccount,
        namespace: String,
        name: String,
        prune: Boolean,
        dryRun: Boolean,
        force: Boolean,
    ): Result<Unit> = argoCatching("Failed to sync application '$name'") {
        clientFor(account).sync(namespace, name, prune, dryRun, force)
    }

    override fun rollback(
        account: ArgoCdAccount,
        namespace: String,
        name: String,
        historyId: Long,
    ): Result<Unit> = argoCatching("Failed to roll back application '$name'") {
        clientFor(account).rollback(namespace, name, historyId)
    }

    override fun terminateOperation(
        account: ArgoCdAccount,
        namespace: String,
        name: String,
    ): Result<Unit> = argoCatching("Failed to stop syncing application '$name'") {
        clientFor(account).terminateOperation(namespace, name)
    }

    override fun resourceDiff(
        account: ArgoCdAccount,
        appNamespace: String,
        appName: String,
        group: String,
        kind: String,
        namespace: String,
        name: String,
    ): Result<String> = argoCatching("Failed to compare $kind '$name'") {
        clientFor(account).resourceDiffJSON(appNamespace, appName, group, kind, namespace, name)
    }

    private inner class NativeSsoLogin(private val login: SSOLogin) : ArgoCdSsoLogin {
        override val url: String = login.url()

        override fun awaitAnswer(): Result<Unit> =
            argoCatching("Failed to sign in to Argo CD") { login.awaitAnswer() }

        override fun token(): Result<String> =
            argoCatching("Failed to sign in to Argo CD") { login.token() }

        override fun close() = login.cancel()
    }

    private companion object {
        const val TAG = "$APP_LOG_TAG_PREFIX/ArgoCdBridge"
    }
}
