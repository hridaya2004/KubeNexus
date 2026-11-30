package dev.hridaya.kubenexus.data.source.local

import dev.hridaya.kubenexus.domain.model.LogLevel
import dev.hridaya.kubenexus.domain.model.LogcatEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogcatCollectorTest {

    private class FakeLogcatDataSource : LogcatLocalDataSource {
        var streams = 0
        var clears = 0
        var current = Channel<List<LogcatEntry>>(Channel.UNLIMITED)

        override fun streamLogs(maxBufferSize: Int): Flow<List<LogcatEntry>> {
            streams++
            current = Channel(Channel.UNLIMITED)
            return current.receiveAsFlow()
        }

        override suspend fun dumpLogs(maxLines: Int): List<LogcatEntry> = emptyList()

        override suspend fun clearLogs() {
            clears++
        }
    }

    private fun entry(id: Long) = LogcatEntry(
        id = id,
        timestamp = "",
        pid = "1",
        tid = "1",
        level = LogLevel.INFO,
        tag = "KubeNexus/Test",
        message = "line $id",
        raw = "line $id",
    )

    private fun TestScope.collector(source: FakeLogcatDataSource) =
        LogcatCollector(source, backgroundScope)

    @Test
    fun `nothing is collected until it is started`() = runTest(UnconfinedTestDispatcher()) {
        val source = FakeLogcatDataSource()

        collector(source)

        assertEquals(0, source.streams)
    }

    @Test
    fun `lines logged after start are kept without any screen collecting`() =
        runTest(UnconfinedTestDispatcher()) {
            val source = FakeLogcatDataSource()
            val collector = collector(source)

            collector.start()
            source.current.send(listOf(entry(1), entry(2)))

            assertEquals(listOf(1L, 2L), collector.logs.value.map { it.id })
        }

    @Test
    fun `starting twice collects once`() = runTest(UnconfinedTestDispatcher()) {
        val source = FakeLogcatDataSource()
        val collector = collector(source)

        collector.start()
        collector.start()

        assertEquals(1, source.streams)
    }

    @Test
    fun `clearing empties the buffer and collects afresh`() = runTest(UnconfinedTestDispatcher()) {
        val source = FakeLogcatDataSource()
        val collector = collector(source)
        collector.start()
        source.current.send(listOf(entry(1)))

        collector.clear()

        assertEquals(1, source.clears)
        assertEquals(2, source.streams)
        assertTrue(collector.logs.value.isEmpty())
        source.current.send(listOf(entry(2)))
        assertEquals(listOf(2L), collector.logs.value.map { it.id })
    }
}
