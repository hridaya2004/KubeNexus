package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.testing.FakeArgoCdRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginToArgoCdUseCaseTest {

    private val repository = FakeArgoCdRepository()
    private val login = LoginToArgoCdUseCase(repository)
    private val server = ArgoCdServer("argocd.example.com")

    @Test
    fun `an incomplete form is refused before the server is asked`() = runTest {
        val incomplete = listOf(
            ArgoCdServer(" ") to ArgoCdCredentials.Token("t"),
            server to ArgoCdCredentials.Token(" "),
            server to ArgoCdCredentials.Password("", "secret"),
            server to ArgoCdCredentials.Password("admin", ""),
        )

        for ((address, credentials) in incomplete) {
            val result = login(address, credentials)
            assertTrue("$credentials", (result as Result.Error).error is AppError.Validation)
        }
        assertTrue(repository.logins.isEmpty())
    }

    @Test
    fun `a complete form is sent as it is`() = runTest {
        val credentials = ArgoCdCredentials.Password("admin", " spaces count ")

        assertEquals(Result.Success(Unit), login(server, credentials))
        assertEquals(listOf(server to credentials), repository.logins)
    }
}
