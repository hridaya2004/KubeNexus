package dev.hridaya.kubenexus.data.argocd

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.core.common.result.onError
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdAccount
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridge
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdSsoLogin
import dev.hridaya.kubenexus.data.source.local.readablePreferences
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoApplicationDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoCdAccountInfoDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoResourceDiffDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.data.source.remote.dto.K8sListDto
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
import dev.hridaya.kubenexus.domain.argocd.ArgoResourceDiff
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

/** What is kept of a sign-in, encrypted as a whole. A password is never part of it. */
@Serializable
internal data class StoredArgoCdSession(
    val address: String,
    val username: String,
    /** Null once the server stopped accepting it. */
    val token: String?,
    /** The token was made for this sign-in, so signing out may revoke it. */
    @SerialName("ownsToken")
    val isTokenOwned: Boolean,
    val trustedCertificate: String? = null,
)

internal class ArgoCdRepositoryImpl @Inject constructor(
    @param:ArgoCdPreferences private val dataStore: DataStore<Preferences>,
    private val encryptor: KubeconfigEncryptor,
    private val bridge: ArgoCdBridge,
    private val dispatcherProvider: DispatcherProvider,
) : ArgoCdRepository {

    private val stored: Flow<StoredArgoCdSession?> = dataStore.readablePreferences
        .map { it[KEY_SESSION] }
        .distinctUntilChanged()
        .map { it?.let(::decrypt) }
        .flowOn(dispatcherProvider.io)

    override val session: Flow<ArgoCdSession?> = stored.map { session ->
        session?.let { ArgoCdSession(it.server, it.username, isSignedIn = it.token != null) }
    }

    override suspend fun checkServer(server: ArgoCdServer): Result<ArgoCdServerCheck> =
        withContext(dispatcherProvider.io) { bridge.checkServer(server) }

    override suspend fun login(server: ArgoCdServer, credentials: ArgoCdCredentials): Result<Unit> =
        withContext(dispatcherProvider.io) {
            when (credentials) {
                is ArgoCdCredentials.Password ->
                    bridge.login(server, credentials.username.trim(), credentials.password)
                        .flatMap { store(server, it, ownsToken = true) }

                is ArgoCdCredentials.Token ->
                    store(server, credentials.token.trim(), ownsToken = false)
            }
        }

    override suspend fun loginWithSso(
        server: ArgoCdServer,
        openBrowser: (url: String) -> Unit,
        awaitOnScreen: suspend () -> Unit,
    ): Result<Unit> = withContext(dispatcherProvider.io) {
        bridge.startSsoLogin(server)
            .flatMap { login ->
                login.use {
                    openBrowser(it.url)
                    it.cancellableAnswer().flatMap { _ ->
                        awaitOnScreen()
                        it.token()
                    }
                }
            }
            .flatMap { store(server, it, ownsToken = true) }
    }

    /** The native wait cannot be interrupted, so a cancelled one is ended by closing the login. */
    private suspend fun ArgoCdSsoLogin.cancellableAnswer(): Result<Unit> = coroutineScope {
        val answer = async { awaitAnswer() }
        try {
            answer.await()
        } finally {
            close()
        }
    }

    /** Keeps a [token] once the server has accepted it and said whose it is. */
    private suspend fun store(server: ArgoCdServer, token: String, ownsToken: Boolean): Result<Unit> =
        bridge.username(ArgoCdAccount(server, token)).map { username ->
            write(
                StoredArgoCdSession(
                    address = server.address.trim(),
                    trustedCertificate = server.trustedCertificate,
                    username = username,
                    token = token,
                    isTokenOwned = ownsToken,
                ),
            )
        }

    override suspend fun logout(): Result<Unit> = withContext(dispatcherProvider.io) {
        val session = stored.first()
        dataStore.edit { it.remove(KEY_SESSION) }
        val account = session?.takeIf { it.isTokenOwned }?.account
        if (account == null) Result.Success(Unit) else bridge.revokeToken(account)
    }

    override suspend fun accountInfo(): Result<ArgoCdAccountInfo> = signedIn { account ->
        bridge.accountInfo(account).decoded(ArgoCdAccountInfoDto.serializer()) { it.toDomain() }
    }

    override suspend fun applications(): Result<List<ArgoApplication>> = signedIn { account ->
        bridge.listApplications(account)
            .decoded(K8sListDto.serializer(ArgoApplicationDto.serializer())) { list ->
                list.items.map { it.toArgoApplication() }.sortedBy { it.id.name }
            }
    }

    override suspend fun application(
        id: ArgoApplicationId,
        refresh: ApplicationRefresh?,
    ): Result<ArgoApplicationDetails> = signedIn { account ->
        bridge.getApplication(account, id.namespace, id.name, refresh?.name.orEmpty().lowercase())
            .decoded(ArgoApplicationDto.serializer()) { it.toArgoApplicationDetails() }
    }

    override suspend fun sync(id: ArgoApplicationId, options: SyncOptions): Result<Unit> =
        signedIn { account ->
            bridge.sync(
                account,
                id.namespace,
                id.name,
                prune = options.shouldPrune,
                dryRun = options.isDryRun,
                force = options.shouldForce,
            )
        }

    override suspend fun rollback(id: ArgoApplicationId, historyId: Long): Result<Unit> =
        signedIn { bridge.rollback(it, id.namespace, id.name, historyId) }

    override suspend fun terminateSync(id: ArgoApplicationId): Result<Unit> =
        signedIn { bridge.terminateOperation(it, id.namespace, id.name) }

    override suspend fun resourceDiff(
        id: ArgoApplicationId,
        resource: ManagedResource,
    ): Result<ArgoResourceDiff> = signedIn { account ->
        bridge.resourceDiff(
            account,
            appNamespace = id.namespace,
            appName = id.name,
            group = resource.group,
            kind = resource.kind,
            namespace = resource.namespace,
            name = resource.name,
        ).decoded(ArgoResourceDiffDto.serializer()) { it.toDomain() }
    }

    /** Runs [call] with the token, and drops a token the server no longer accepts. */
    private suspend fun <T> signedIn(call: (ArgoCdAccount) -> Result<T>): Result<T> =
        withContext(dispatcherProvider.io) {
            val session = stored.first()
            val account = session?.account
                ?: return@withContext Result.Error(AppError.Unauthorized("Sign in to Argo CD first"))
            call(account).onError { error ->
                // Not if the user has signed in again in the meantime.
                if (error is AppError.Unauthorized && stored.first() == session) {
                    write(session.copy(token = null))
                }
            }
        }

    private inline fun <D, T> Result<String>.decoded(
        serializer: DeserializationStrategy<D>,
        transform: (D) -> T,
    ): Result<T> = flatMap { json ->
        try {
            Result.Success(transform(K8sJson.decodeFromString(serializer, json)))
        } catch (e: SerializationException) {
            Result.Error(AppError.Unknown("Could not read what Argo CD answered", e))
        }
    }

    private suspend fun write(session: StoredArgoCdSession) {
        val json = K8sJson.encodeToString(StoredArgoCdSession.serializer(), session)
        val encrypted = encryptor.encrypt(json)
        dataStore.edit { it[KEY_SESSION] = encrypted }
    }

    /** Null, as if never signed in, when this device's key can no longer read it. */
    private fun decrypt(encrypted: String): StoredArgoCdSession? = try {
        encryptor.decryptOrEmpty(encrypted).takeIf { it.isNotEmpty() }
            ?.let { K8sJson.decodeFromString(StoredArgoCdSession.serializer(), it) }
    } catch (_: SerializationException) {
        null
    }

    private val StoredArgoCdSession.server: ArgoCdServer
        get() = ArgoCdServer(address, trustedCertificate)

    private val StoredArgoCdSession.account: ArgoCdAccount?
        get() = token?.let { ArgoCdAccount(server, it) }

    private companion object {
        val KEY_SESSION = stringPreferencesKey("argocd_session")
    }
}
