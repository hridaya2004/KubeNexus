package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.core.common.result.AppError
import org.junit.Assert.assertEquals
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
}
