package dev.hridaya.kubenexus.core.common.result

import kotlin.coroutines.cancellation.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CatchingResultTest {

    private fun run(block: () -> Result<Int>) =
        catchingResult({ AppError.Network(it.message.orEmpty()) }, block)

    @Test
    fun `passes results through and turns failures into errors`() {
        assertEquals(Result.Success(1), run { Result.Success(1) })
        assertEquals(Result.Error(AppError.Network("no route")), run { error("no route") })
    }

    @Test
    fun `throws cancellation on`() {
        assertThrows(CancellationException::class.java) { run { throw CancellationException() } }
    }
}
