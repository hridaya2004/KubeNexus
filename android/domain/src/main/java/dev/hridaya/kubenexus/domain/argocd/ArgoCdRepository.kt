package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow

/**
 * The Argo CD server the user signed in to, through its own API and independent of the active
 * cluster.
 *
 * Any call may find that the sign-in has run out. It then fails with
 * [dev.hridaya.kubenexus.core.common.result.AppError.Unauthorized] and [session] says so too.
 */
interface ArgoCdRepository {

    /** Null until the user first signs in, and again after they sign out. */
    val session: Flow<ArgoCdSession?>

    /** Makes sure of [server] before anything is sent to it, then asks how its users sign in. */
    suspend fun checkServer(server: ArgoCdServer): Result<ArgoCdServerCheck>

    suspend fun login(server: ArgoCdServer, credentials: ArgoCdCredentials): Result<Unit>

    /**
     * Signs in through the server's identity provider. [openBrowser] gets the page to show.
     * Once the user is done there, [awaitOnScreen] must return only when the app is visible again,
     * as Android gives it no network behind the browser. Cancelling the call gives the sign-in up.
     */
    suspend fun loginWithSso(
        server: ArgoCdServer,
        openBrowser: (url: String) -> Unit,
        awaitOnScreen: suspend () -> Unit,
    ): Result<Unit>

    /**
     * Forgets the sign-in whatever happens. An error means only that the server could not be told,
     * so the token stays valid there until it runs out.
     */
    suspend fun logout(): Result<Unit>

    suspend fun accountInfo(): Result<ArgoCdAccountInfo>

    /** Every application the user may see, by name. */
    suspend fun applications(): Result<List<ArgoApplication>>

    suspend fun application(
        id: ArgoApplicationId,
        refresh: ApplicationRefresh? = null,
    ): Result<ArgoApplicationDetails>

    /** Starts a sync and returns without waiting for it. */
    suspend fun sync(id: ArgoApplicationId, options: SyncOptions): Result<Unit>

    /** Starts a sync back to an earlier deployment, see [ApplicationDeployment.historyId]. */
    suspend fun rollback(id: ArgoApplicationId, historyId: Long): Result<Unit>

    /** Stops the sync that is running. */
    suspend fun terminateSync(id: ArgoApplicationId): Result<Unit>

    suspend fun resourceDiff(
        id: ArgoApplicationId,
        resource: ManagedResource,
    ): Result<ArgoResourceDiff>
}
