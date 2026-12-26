package dev.hridaya.kubenexus.presentation.testing

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.pods.PodMetricSample
import dev.hridaya.kubenexus.domain.pods.PodRepository
import dev.hridaya.kubenexus.domain.pods.TerminalListener
import dev.hridaya.kubenexus.domain.pods.TerminalSession
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

/** Every container answers with logs, and with every shell that is not in [missingShells]. */
internal class FakePodRepository : PodRepository {
    data class LogRequest(
        val container: ContainerRef,
        val tailLines: Long,
        val isPrevious: Boolean = false,
    )

    class FakeSession(private val listener: TerminalListener) : TerminalSession {
        var isClosed = false
        override fun write(input: String) = Unit
        override fun writeBytes(bytes: ByteArray) = Unit
        override fun close() {
            if (!isClosed) {
                isClosed = true
                listener.onDone()
            }
        }

        fun remoteExit() = listener.onDone()

        fun reportMissing() {
            listener.onCommandNotFound()
            listener.onDone()
        }

        fun refuse(message: String) {
            listener.onError(message)
            listener.onDone()
        }
    }

    var onFetch: suspend (ContainerRef) -> Result<String> = {
        Result.Success("${it.container} one\n${it.container} two\n")
    }
    val fetches = mutableListOf<LogRequest>()

    /** A followed stream stays open until cancelled, like the real one. */
    var onStream: (ContainerRef) -> Flow<String> = {
        flow {
            emit("${it.container} live")
            awaitCancellation()
        }
    }
    val streams = mutableListOf<LogRequest>()
    var openStreams = 0

    /** Shells the fake container does not have; exec reports them as missing. */
    val missingShells = mutableListOf<String>()
    val execCommands = mutableListOf<String>()
    val sessions = mutableListOf<FakeSession>()

    override suspend fun getSinglePodMetrics(
        clusterId: String?,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?> = Result.Success(null)

    override suspend fun getPodLogs(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
        isPrevious: Boolean,
    ): Result<String> {
        fetches += LogRequest(container, tailLines, isPrevious)
        return onFetch(container)
    }

    override fun streamPodLogs(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
    ): Flow<String> = onStream(container)
        .onStart {
            streams += LogRequest(container, tailLines)
            openStreams++
        }
        .onCompletion { openStreams-- }

    override suspend fun startExecSession(
        clusterId: String?,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession> {
        execCommands += command
        val session = FakeSession(listener)
        sessions += session
        if (command in missingShells) session.reportMissing()
        return Result.Success(session)
    }
}
