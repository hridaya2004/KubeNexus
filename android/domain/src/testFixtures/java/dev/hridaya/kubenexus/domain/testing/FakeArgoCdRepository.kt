package dev.hridaya.kubenexus.domain.testing

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.ApplicationRefresh
import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.ArgoCdAccountInfo
import dev.hridaya.kubenexus.domain.argocd.ArgoCdCredentials
import dev.hridaya.kubenexus.domain.argocd.ArgoCdRepository
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServerCheck
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions
import dev.hridaya.kubenexus.domain.argocd.ArgoResourceDiff
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** An in-memory Argo CD server. It records every change asked of it and answers with [changeResult]. */
class FakeArgoCdRepository : ArgoCdRepository {

    override val session = MutableStateFlow<ArgoCdSession?>(null)

    var onCheckServer: (ArgoCdServer) -> Result<ArgoCdServerCheck> = {
        Result.Success(
            ArgoCdSignInOptions("Log in via Pocket ID", isSsoForWebOnly = false, hasPassword = true),
        )
    }
    var loginResult: Result<Unit> = Result.Success(Unit)

    /** Completes a sign-in that went to the browser. */
    val ssoAnswer = CompletableDeferred<Result<Unit>>()
    var logoutResult: Result<Unit> = Result.Success(Unit)
    var accountInfoResult: Result<ArgoCdAccountInfo> =
        Result.Success(ArgoCdAccountInfo("v3.6.7", "https://id.example.com", listOf("ops")))
    var applicationsResult: Result<List<ArgoApplication>> = Result.Success(emptyList())

    /** Answers each read of an application; replace it to vary the answer per call. */
    var onApplication: (ApplicationRefresh?) -> Result<ArgoApplicationDetails> =
        { Result.Error(AppError.NotFound("not found")) }
    var changeResult: Result<Unit> = Result.Success(Unit)
    var diffResult: Result<ArgoResourceDiff> = Result.Success(ArgoResourceDiff(null, null))

    val logins = mutableListOf<Pair<ArgoCdServer, ArgoCdCredentials>>()
    val changes = mutableListOf<String>()
    val refreshes = mutableListOf<ApplicationRefresh?>()
    var applicationsReads = 0
        private set

    override suspend fun checkServer(server: ArgoCdServer) = onCheckServer(server)

    override suspend fun login(server: ArgoCdServer, credentials: ArgoCdCredentials): Result<Unit> {
        logins += server to credentials
        return loginResult
    }

    override suspend fun loginWithSso(
        server: ArgoCdServer,
        openBrowser: (url: String) -> Unit,
        awaitOnScreen: suspend () -> Unit,
    ): Result<Unit> {
        openBrowser("https://id.example.com/authorize")
        return ssoAnswer.await().also { awaitOnScreen() }
    }

    override suspend fun logout(): Result<Unit> {
        session.value = null
        return logoutResult
    }

    override suspend fun accountInfo() = accountInfoResult

    override suspend fun applications(): Result<List<ArgoApplication>> {
        applicationsReads++
        return applicationsResult
    }

    override suspend fun application(
        id: ArgoApplicationId,
        refresh: ApplicationRefresh?,
    ): Result<ArgoApplicationDetails> {
        refreshes += refresh
        return onApplication(refresh)
    }

    override suspend fun sync(id: ArgoApplicationId, options: SyncOptions): Result<Unit> =
        change("sync ${id.name} $options")

    override suspend fun rollback(id: ArgoApplicationId, historyId: Long): Result<Unit> =
        change("rollback ${id.name} $historyId")

    override suspend fun terminateSync(id: ArgoApplicationId): Result<Unit> =
        change("terminate ${id.name}")

    override suspend fun resourceDiff(
        id: ArgoApplicationId,
        resource: ManagedResource,
    ): Result<ArgoResourceDiff> = diffResult

    private fun change(what: String): Result<Unit> {
        changes += what
        return changeResult
    }
}
