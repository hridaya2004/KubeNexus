package dev.hridaya.kubenexus.data.argocd

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdAccount
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridge
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdSsoLogin
import dev.hridaya.kubenexus.domain.argocd.ApplicationRefresh
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.ArgoCdAccountInfo
import dev.hridaya.kubenexus.domain.argocd.ArgoCdCredentials
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ArgoCdRepositoryImplTest {

    @get:Rule
    val folder: TemporaryFolder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val bridge = FakeArgoCdBridge()
    private val file by lazy { File(folder.root, "test.preferences_pb") }
    private val dataStore by lazy {
        PreferenceDataStoreFactory.create(scope = scope.backgroundScope, produceFile = { file })
    }
    private val server = ArgoCdServer("argocd.example.com", trustedCertificate = "AB:CD")
    private val guestbook = ArgoApplicationId("argocd", "guestbook")

    private fun repository(
        encryptor: AesGcmKubeconfigEncryptor = AesGcmKubeconfigEncryptor(AesGcmKubeconfigEncryptor.generateKey()),
    ) = ArgoCdRepositoryImpl(dataStore, encryptor, bridge, TestDispatcherProvider(dispatcher))

    @Test
    fun `a sign-in is kept without the password and with nothing readable on disk`() = scope.runTest {
        val repository = repository()

        val result = repository.login(server, ArgoCdCredentials.Password("admin", "s3cret-password"))

        assertEquals(Result.Success(Unit), result)
        assertEquals(ArgoCdSession(server, "admin", isSignedIn = true), repository.session.first())
        val onDisk = file.readBytes().decodeToString()
        for (secret in listOf("session-token", "s3cret-password", "argocd.example.com")) {
            assertFalse("$secret is on disk", secret in onDisk)
        }
    }

    @Test
    fun `a token the server does not accept is not kept`() = scope.runTest {
        val repository = repository()
        bridge.acceptedToken = "another"

        val result = repository.login(server, ArgoCdCredentials.Token("stale"))

        assertTrue((result as Result.Error).error is AppError.Unauthorized)
        assertNull(repository.session.first())
    }

    @Test
    fun `a sign-in that ran out keeps the server to sign in to again`() = scope.runTest {
        val repository = repository()
        repository.login(server, ArgoCdCredentials.Password("admin", "secret"))
        bridge.acceptedToken = "another"

        val result = repository.applications()

        assertTrue((result as Result.Error).error is AppError.Unauthorized)
        assertEquals(ArgoCdSession(server, "admin", isSignedIn = false), repository.session.first())
    }

    @Test
    fun `signing out revokes only a token made for the sign-in`() = scope.runTest {
        val repository = repository()

        repository.login(server, ArgoCdCredentials.Token("session-token"))
        assertEquals(Result.Success(Unit), repository.logout())
        assertTrue(bridge.revoked.isEmpty())

        repository.login(server, ArgoCdCredentials.Password("admin", "secret"))
        bridge.revokeResult = Result.Error(AppError.Unknown("unreachable"))
        assertTrue(repository.logout() is Result.Error)
        assertEquals(listOf("session-token"), bridge.revoked)
        // Signed out all the same.
        assertNull(repository.session.first())
    }

    @Test
    fun `single sign-on opens the browser and keeps the token it ends with`() = scope.runTest {
        val repository = repository()

        val result = repository.loginWithSso(
            server,
            openBrowser = { bridge.calls += "open $it" },
            awaitOnScreen = { bridge.calls += "on screen" },
        )

        assertEquals(Result.Success(Unit), result)
        assertEquals(
            listOf("open https://id.example.com", "answer", "on screen", "token"),
            bridge.calls,
        )
        assertTrue(bridge.isSsoClosed)
        assertEquals(true, repository.session.first()?.isSignedIn)
    }

    @Test
    fun `a sign-in this device can no longer decrypt counts as none`() = scope.runTest {
        repository().login(server, ArgoCdCredentials.Password("admin", "secret"))

        val withAnotherKey = repository()

        assertNull(withAnotherKey.session.first())
    }

    @Test
    fun `calls carry the account and what the user chose`() = scope.runTest {
        val repository = repository()
        repository.login(server, ArgoCdCredentials.Password("admin", "secret"))

        repository.application(guestbook, ApplicationRefresh.Hard)
        repository.sync(guestbook, SyncOptions(shouldPrune = true))
        repository.rollback(guestbook, 7)
        repository.resourceDiff(
            guestbook,
            ManagedResource("apps", "Deployment", "web", "api", SyncStatus.OutOfSync, null, false),
        )

        assertEquals(
            listOf(
                "get argocd/guestbook hard",
                "sync argocd/guestbook prune=true dryRun=false force=false",
                "rollback argocd/guestbook 7",
                "diff argocd/guestbook apps/Deployment web/api",
            ),
            bridge.calls,
        )
    }

    @Test
    fun `a local account has no identity provider or groups`() = scope.runTest {
        val repository = repository()
        repository.login(server, ArgoCdCredentials.Password("admin", "secret"))

        assertEquals(
            Result.Success(ArgoCdAccountInfo("v3.6.7", identityProvider = null, groups = emptyList())),
            repository.accountInfo(),
        )
    }

    @Test
    fun `nothing is asked of a server before signing in`() = scope.runTest {
        assertTrue((repository().applications() as Result.Error).error is AppError.Unauthorized)
        assertTrue(bridge.calls.isEmpty())
    }

    private class FakeArgoCdBridge : ArgoCdBridge {
        var acceptedToken = "session-token"
        var revokeResult: Result<Unit> = Result.Success(Unit)
        var isSsoClosed = false
        val revoked = mutableListOf<String>()
        val calls = mutableListOf<String>()

        private fun <T> authorized(account: ArgoCdAccount, answer: T): Result<T> =
            if (account.token == acceptedToken) {
                Result.Success(answer)
            } else {
                Result.Error(AppError.Unauthorized("token is expired"))
            }

        override fun checkServer(server: ArgoCdServer) =
            Result.Success(ArgoCdSignInOptions(ssoLabel = null, isSsoForWebOnly = false, hasPassword = true))

        override fun login(server: ArgoCdServer, username: String, password: String) =
            Result.Success("session-token")

        override fun startSsoLogin(server: ArgoCdServer): Result<ArgoCdSsoLogin> =
            Result.Success(
                object : ArgoCdSsoLogin {
                    override val url = "https://id.example.com"
                    override fun awaitAnswer(): Result<Unit> {
                        calls += "answer"
                        return Result.Success(Unit)
                    }

                    override fun token(): Result<String> {
                        calls += "token"
                        return Result.Success("session-token")
                    }

                    override fun close() {
                        isSsoClosed = true
                    }
                },
            )

        override fun username(account: ArgoCdAccount) = authorized(account, "admin")

        override fun accountInfo(account: ArgoCdAccount) =
            authorized(account, """{"version":"v3.6.7","issuer":"argocd","groups":null}""")

        override fun revokeToken(account: ArgoCdAccount): Result<Unit> {
            revoked += account.token
            return revokeResult
        }

        override fun listApplications(account: ArgoCdAccount) = authorized(account, """{"items":null}""")

        override fun getApplication(
            account: ArgoCdAccount,
            namespace: String,
            name: String,
            refresh: String,
        ): Result<String> {
            calls += "get $namespace/$name $refresh"
            return authorized(account, "{}")
        }

        override fun sync(
            account: ArgoCdAccount,
            namespace: String,
            name: String,
            prune: Boolean,
            dryRun: Boolean,
            force: Boolean,
        ): Result<Unit> {
            calls += "sync $namespace/$name prune=$prune dryRun=$dryRun force=$force"
            return authorized(account, Unit)
        }

        override fun rollback(
            account: ArgoCdAccount,
            namespace: String,
            name: String,
            historyId: Long,
        ): Result<Unit> {
            calls += "rollback $namespace/$name $historyId"
            return authorized(account, Unit)
        }

        override fun terminateOperation(
            account: ArgoCdAccount,
            namespace: String,
            name: String,
        ): Result<Unit> = authorized(account, Unit)

        override fun resourceDiff(
            account: ArgoCdAccount,
            appNamespace: String,
            appName: String,
            group: String,
            kind: String,
            namespace: String,
            name: String,
        ): Result<String> {
            calls += "diff $appNamespace/$appName $group/$kind $namespace/$name"
            return authorized(account, "{}")
        }
    }
}
