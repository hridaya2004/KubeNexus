package dev.hridaya.kubenexus.presentation.logs

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.testing.FakeLogPasteRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.testing.FakePodRepository
import dev.hridaya.kubenexus.presentation.testing.english
import dev.hridaya.kubenexus.presentation.testing.logReadersOf
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogReaderTest {

    private val dispatcher = StandardTestDispatcher()
    private val network = FakeNetworkMonitor()
    private val pods = FakePodRepository()
    private val pastes = FakeLogPasteRepository()

    private val app = LogSource(ContainerRef("default", "web-1", "app"), "[app] ")
    private val proxy = LogSource(ContainerRef("default", "web-1", "proxy"), "[proxy] ")
    private var found: Result<List<LogSource>> = Result.Success(listOf(app, proxy))

    @Test
    fun `a container that cannot be read leaves a notice, and the others still show`() =
        readerTest { logs ->
            pods.onFetch = {
                if (it.container == "proxy") {
                    Result.Error(AppError.Network("waiting to start"))
                } else {
                    Result.Success("one\ntwo\n")
                }
            }
            logs.fetch()

            assertEquals(listOf("[app] one", "[app] two"), logs.state.value.lines)
            assertEquals(
                listOf("[proxy] Error reading logs: waiting to start"),
                logs.state.value.notices.map { it.english },
            )
            assertFalse(logs.state.value.isLoading)
        }

    @Test
    fun `blank lines are kept inside the output but not after it`() = readerTest { logs ->
        found = Result.Success(listOf(app.copy(tag = "")))
        pods.onFetch = { Result.Success("one\n\ntwo\n") }
        logs.fetch()
        assertEquals(listOf("one", "", "two"), logs.state.value.lines)

        pods.onFetch = { Result.Success("") }
        logs.fetch()
        assertEquals(emptyList<String>(), logs.state.value.lines)
        assertEquals(emptyList<String>(), logs.state.value.notices.map { it.english })
    }

    @Test
    fun `containers share the lines the view can hold`() = readerTest { logs ->
        logs.fetch()
        assertEquals(listOf(250L, 250L), pods.fetches.map { it.tailLines })

        pods.fetches.clear()
        logs.fetch(all = true)
        assertEquals(listOf(2_500L, 2_500L), pods.fetches.map { it.tailLines })
    }

    @Test
    fun `the run before the last restart is read when asked for, and said to be that`() = readerTest { logs ->
        found = Result.Success(listOf(app))
        pods.onFetch = { Result.Success("panic") }
        logs.onAction(LogsUiAction.FetchPrevious)
        settle()

        assertTrue(pods.fetches.single().isPrevious)
        assertEquals(listOf("[app] panic"), logs.state.value.lines)
        assertEquals(listOf("From before the last restart"), logs.state.value.notices.map { it.english })
    }

    @Test
    fun `nothing to read is said, and so is why it could not be found out`() = readerTest { logs ->
        found = Result.Success(emptyList())
        logs.fetch()
        assertEquals(listOf("There are no pods to read logs from"), logs.state.value.notices.map { it.english })

        found = Result.Error(AppError.Forbidden("pods is forbidden"))
        logs.toggleStream()
        assertEquals(listOf("Error reading logs: pods is forbidden"), logs.state.value.notices.map { it.english })
        assertFalse(logs.state.value.isStreaming)
    }

    @Test
    fun `opening reads once, and again only while there is nothing to show`() = readerTest { logs ->
        pods.onFetch = { Result.Error(AppError.Network("connection reset")) }
        logs.open()
        settle()
        assertEquals(2, pods.fetches.size)

        pods.onFetch = { Result.Success("recovered") }
        logs.open()
        settle()
        assertEquals(listOf("[app] recovered", "[proxy] recovered"), logs.state.value.lines)
        assertEquals(emptyList<String>(), logs.state.value.notices.map { it.english })

        logs.open()
        settle()
        assertEquals(4, pods.fetches.size)
    }

    @Test
    fun `a stream replaces fetched lines and stays live when one container ends`() =
        readerTest { logs ->
            pods.onStream = {
                if (it.container == "proxy") flowOf("bye") else flowOf("hi").onCompletion { awaitCancellation() }
            }
            logs.fetch()
            logs.toggleStream()

            val state = logs.state.value
            assertEquals(setOf("[app] hi", "[proxy] bye"), state.lines.toSet())
            assertEquals(listOf("[proxy] Log stream ended"), state.notices.map { it.english })
            assertTrue(state.isStreaming)
            assertEquals(1, pods.openStreams)

            logs.toggleStream()
            assertFalse(logs.state.value.isStreaming)
            assertEquals(0, pods.openStreams)
        }

    @Test
    fun `a stream that breaks says why and is no longer live`() = readerTest { logs ->
        found = Result.Success(listOf(app.copy(tag = "")))
        pods.onStream = {
            flow {
                emit("GET /healthz 200")
                throw IOException("unexpected EOF")
            }
        }
        logs.toggleStream()

        assertEquals(listOf("GET /healthz 200"), logs.state.value.lines)
        assertEquals(listOf("Log stream closed: unexpected EOF"), logs.state.value.notices.map { it.english })
        assertFalse(logs.state.value.isStreaming)
    }

    @Test
    fun `only the newest lines are kept, and they keep their numbers`() = readerTest { logs ->
        found = Result.Success(listOf(app.copy(tag = "")))
        pods.onStream = { (1..6_000).map { number -> "line $number" }.asFlow() }
        logs.toggleStream()

        val state = logs.state.value
        assertEquals(MAX_LOG_LINES, state.lines.size)
        assertEquals("line 6000", state.lines.last())
        assertEquals("line ${state.firstLineNumber}", state.lines.first())
    }

    @Test
    fun `a live stream closes while the screen is hidden and reopens with it`() =
        readerTest { logs ->
            logs.pause()
            logs.resume()
            settle()
            assertEquals("a stream nobody started", 0, pods.openStreams)

            logs.toggleStream()
            logs.pause()
            settle()
            assertEquals(0, pods.openStreams)

            logs.resume()
            settle()
            assertEquals(2, pods.openStreams)
            assertTrue(logs.state.value.isStreaming)
        }

    @Test
    fun `a lost network ends the stream, and its return reads the logs again`() =
        readerTest { logs ->
            logs.toggleStream()
            network.isOnline.value = false
            settle()

            assertFalse(logs.state.value.isStreaming)
            assertFalse(logs.state.value.isConnected)
            assertEquals(2, logs.state.value.lines.size)
            assertEquals(
                listOf("Network disconnected - log stream stopped"),
                logs.state.value.notices.map { it.english },
            )

            network.isOnline.value = true
            settle()
            assertEquals(4, logs.state.value.lines.size)
            assertEquals(emptyList<String>(), logs.state.value.notices.map { it.english })
            assertTrue(logs.state.value.isConnected)
        }

    @Test
    fun `logs nobody opened are not read when the network returns`() = readerTest {
        network.isOnline.value = false
        settle()
        network.isOnline.value = true
        settle()

        assertEquals(emptyList<Any>(), pods.fetches)
    }

    @Test
    fun `clearing leaves a stream running but drops a fetch`() = readerTest { logs ->
        logs.toggleStream()
        logs.onAction(LogsUiAction.Clear)
        settle()
        assertEquals(emptyList<String>(), logs.state.value.lines)
        assertTrue(logs.state.value.isStreaming)
        assertEquals(2, pods.openStreams)

        logs.toggleStream()
        logs.onAction(LogsUiAction.Fetch())
        runCurrent()
        logs.onAction(LogsUiAction.Clear)
        settle()
        assertFalse(logs.state.value.isLoading)
    }

    @Test
    fun `other containers reopen a live stream and empty a fetched view`() = readerTest { logs ->
        logs.toggleStream()
        found = Result.Success(listOf(proxy))
        logs.sourcesChanged()
        settle()
        assertEquals(listOf("[proxy] proxy live"), logs.state.value.lines)

        logs.toggleStream()
        logs.fetch()
        logs.sourcesChanged()
        settle()
        assertEquals(emptyList<String>(), logs.state.value.lines)
    }

    @Test
    fun `an upload answers with its link, and settings choose where it goes`() = readerTest { logs ->
        assertEquals(LogPasteProvider.DEFAULT, logs.state.value.pasteProvider)

        logs.onAction(LogsUiAction.Upload(LogPasteProvider.DEFAULT, "shown to the user"))

        assertEquals(Result.Success(FakeLogPasteRepository.LINK), logs.uploads.first())
        assertEquals("shown to the user", pastes.uploaded)
    }

    private fun readerTest(block: suspend TestScope.(LogReader) -> Unit) = runTest(dispatcher) {
        val logs = logReadersOf(
            dispatcher = dispatcher,
            activeCluster = activeClusterOf(dispatcher, network = network),
            pods = pods,
            pastes = pastes,
            network = network,
        ).create(backgroundScope) { found }
        settle()
        block(logs)
    }

    context(test: TestScope)
    private fun LogReader.fetch(all: Boolean = false) {
        onAction(LogsUiAction.Fetch(all))
        test.settle()
    }

    context(test: TestScope)
    private fun LogReader.toggleStream() {
        onAction(LogsUiAction.ToggleStream)
        test.settle()
    }

    /** A followed stream never ends by itself, so waiting for idle would hang. */
    private fun TestScope.settle() = advanceTimeBy(1_000)
}
