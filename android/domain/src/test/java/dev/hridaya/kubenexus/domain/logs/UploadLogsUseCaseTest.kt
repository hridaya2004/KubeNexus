package dev.hridaya.kubenexus.domain.logs

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.testing.FakeLogPasteRepository
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadLogsUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLogPasteRepository()
    private val useCase = UploadLogsUseCase(
        repository,
        TestDispatcherProvider(dispatcher),
    )

    @Test
    fun `blank logs are refused without contacting the service`() = runTest(dispatcher) {
        val result = useCase(LogPasteProvider.DEFAULT, "   ")

        assertTrue((result as Result.Error).error is AppError.Validation)
        assertNull(repository.uploaded)
    }

    @Test
    fun `credentials are redacted before they leave the device`() = runTest(dispatcher) {
        val result = useCase(
            LogPasteProvider.DEFAULT,
            "2026-08-27 connecting with password=hunter2 as Bearer abc.def",
        )

        assertEquals(Result.Success(FakeLogPasteRepository.LINK), result)
        val sent = repository.uploaded.orEmpty()
        assertFalse(sent.contains("hunter2"))
        assertFalse(sent.contains("abc.def"))
    }
}
