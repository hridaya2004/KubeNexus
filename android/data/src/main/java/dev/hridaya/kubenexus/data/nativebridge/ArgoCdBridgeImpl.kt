package dev.hridaya.kubenexus.data.nativebridge

import android.content.Context
import argocd.Argocd
import argocd.Client
import argocd.SSOLogin
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServerCheck
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions
import dev.hridaya.kubenexus.domain.argocd.ArgoCdUntrustedCertificate
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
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
        id: ArgoApplicationId,
        refresh: String,
    ): Result<String> = argoCatching("Failed to read application '${id.name}'") {
        clientFor(account).getApplicationJSON(id.namespace, id.name, refresh)
    }

    override fun sync(
        account: ArgoCdAccount,
        id: ArgoApplicationId,
        options: SyncOptions,
    ): Result<Unit> = argoCatching("Failed to sync application '${id.name}'") {
        clientFor(account).sync(
            id.namespace,
            id.name,
            options.shouldPrune,
            options.isDryRun,
            options.shouldForce,
        )
    }

    override fun rollback(
        account: ArgoCdAccount,
        id: ArgoApplicationId,
        historyId: Long,
    ): Result<Unit> = argoCatching("Failed to roll back application '${id.name}'") {
        clientFor(account).rollback(id.namespace, id.name, historyId)
    }

    override fun terminateOperation(account: ArgoCdAccount, id: ArgoApplicationId): Result<Unit> =
        argoCatching("Failed to stop syncing application '${id.name}'") {
            clientFor(account).terminateOperation(id.namespace, id.name)
        }

    override fun resourceDiff(
        account: ArgoCdAccount,
        id: ArgoApplicationId,
        resource: ManagedResource,
    ): Result<String> = argoCatching("Failed to compare ${resource.kind} '${resource.name}'") {
        clientFor(account).resourceDiffJSON(
            id.namespace,
            id.name,
            resource.group,
            resource.kind,
            resource.namespace,
            resource.name,
        )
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
