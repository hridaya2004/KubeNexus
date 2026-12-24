package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeErrorTest {

    private val cause = Exception("raw")

    @Test
    fun `the API server's reason decides the kind of error`() {
        assertEquals(AppError.NotFound("m"), nativeError("NotFound", "m", cause))
        assertEquals(AppError.Conflict("m"), nativeError("Conflict", "m", cause))
        assertEquals(AppError.Forbidden("m"), nativeError("Forbidden", "m", cause))
        assertEquals(AppError.Unauthorized("m"), nativeError("Unauthorized", "m", cause))
    }

    @Test
    fun `any other failure keeps its cause`() {
        assertEquals(AppError.Unknown("m", cause), nativeError("", "m", cause))
        assertEquals(AppError.Unknown("m", cause), nativeError("Invalid", "m", cause))
    }

    @Test
    fun `a server that gives no answer is reported without Go's wording`() {
        for (message in listOf(
            """Post "https://10.0.0.5:30443/application.ApplicationService/List": dial tcp 10.0.0.5:30443: connect: software caused connection abort""",
            """reaching argo.example.com: Get "https://argo.example.com/api/version": dial tcp: lookup argo.example.com: no such host""",
            """reaching 10.0.0.5: Get "https://10.0.0.5/api/version": context deadline exceeded""",
        )) {
            val result = Result.Error(AppError.Unknown(message)).withReadableConnectionError()
            assertTrue(message, result.exceptionOrNull() is AppError.Network)
        }
    }

    @Test
    fun `errors about anything but reaching the server keep their words`() {
        for (message in listOf(
            """Get "https://10.0.0.5/api/version": tls: failed to verify certificate""",
            """failed to list refs: Get "https://git.example.com": dial tcp 10.0.0.9:443: connect: connection refused""",
        )) {
            val result = Result.Error(AppError.Unknown(message))
            assertEquals(result, result.withReadableConnectionError())
        }
    }
}
