package dev.hridaya.kubenexus.presentation.pods.detail

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.TerminalSession
import dev.hridaya.kubenexus.domain.usecase.StartExecSessionUseCase
import dev.hridaya.kubenexus.presentation.pods.components.terminal.GhosttyTerminalEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns the interactive shell of a pod's detail screen: picks a shell the container can run,
 * wires the exec session to the terminal engine and reports progress through [state].
 */
internal class PodTerminalController(
    private val scope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
    private val engine: GhosttyTerminalEngine,
    private val startExecSessionUseCase: StartExecSessionUseCase,
    private val state: MutableStateFlow<PodDetailUiState>,
    private val namespace: String,
    private val podName: String,
) {
    private var terminalJob: Job? = null
    private var activeTerminalSession: TerminalSession? = null

    /**
     * Incremented for every attach attempt and on stop. Session callbacks arrive on native
     * threads, possibly after a newer attempt began, and only act if their attempt is current.
     */
    @Volatile
    private var terminalAttempt = 0

    fun start(clusterId: String?, preferredShell: String? = null) {
        stop()
        val cid = clusterId ?: return
        val container = state.value.selectedContainer ?: "default"

        state.update {
            it.copy(
                isTerminalActive = true,
                activeShellCommand = preferredShell ?: "bash"
            )
        }
        showNotice("Attaching to container '$container'...")

        terminalJob = scope.launch(dispatcherProvider.main) {
            val shells = (listOfNotNull(preferredShell) + DEFAULT_SHELLS).distinct()
            for ((index, shell) in shells.withIndex()) {
                if (tryAttachExec(cid, container, shell)) return@launch
                shells.getOrNull(index + 1)?.let { next ->
                    showNotice("$shell is not available, trying $next...")
                }
            }
            state.update { it.copy(isTerminalActive = false) }
            showNotice("No shell found in container '$container' (tried ${shells.joinToString()}).")
        }
    }

    fun stop(notice: String? = "Terminal disconnected") {
        val wasActive = state.value.isTerminalActive
        terminalJob?.cancel()
        terminalJob = null
        terminalAttempt++
        engine.detachSession()
        activeTerminalSession?.let(::closeQuietly)
        activeTerminalSession = null
        state.update { it.copy(isTerminalActive = false) }
        if (wasActive && notice != null) showNotice(notice)
    }

    /**
     * Opens [command] as the terminal's shell. Returns false if the container cannot run it,
     * which the runtime reports as an exec error shortly after the stream opens.
     */
    private suspend fun tryAttachExec(
        clusterId: String,
        container: String,
        command: String,
    ): Boolean {
        val attempt = ++terminalAttempt
        // Set from native callback threads, read here on the main thread.
        val shellMissing = AtomicBoolean(false)
        var attached = false
        // Held until the probe passes, so a failed shell's error never reaches the grid.
        val probeOutput = StringBuilder()
        var live = false
        fun output(text: String) {
            if (attempt != terminalAttempt) return
            synchronized(probeOutput) {
                if (live) engine.feedRemoteOutput(text) else probeOutput.append(text)
            }
        }

        val sessionResult = startExecSessionUseCase(
            clusterId = clusterId,
            namespace = namespace,
            podName = podName,
            containerName = container,
            command = command,
            tty = true,
            onStdout = { text -> output(text) },
            onStderr = { text ->
                if (isMissingExecutable(text)) shellMissing.set(true)
                output(text)
            },
            onError = { err ->
                if (isMissingExecutable(err)) {
                    shellMissing.set(true)
                } else {
                    scope.launch(dispatcherProvider.main) {
                        if (attempt == terminalAttempt && attached) endSession("Shell error: $err")
                    }
                }
            },
            onDone = {
                scope.launch(dispatcherProvider.main) {
                    if (attempt == terminalAttempt && attached) endSession("Session closed")
                }
            },
        )

        val session = when (sessionResult) {
            is Result.Success -> sessionResult.data
            is Result.Error -> {
                showNotice("Failed to start $command: ${sessionResult.error.message}")
                return false
            }

            is Result.Loading -> return false
        }

        try {
            // A missing shell is reported by the runtime just after the stream opens.
            delay(SHELL_PROBE_MS)
        } catch (e: CancellationException) {
            // Stopped while attaching: never leave the session open.
            closeQuietly(session)
            throw e
        }
        if (shellMissing.get() || attempt != terminalAttempt) {
            closeQuietly(session)
            return false
        }

        attached = true
        activeTerminalSession = session
        engine.attachSession(session)
        synchronized(probeOutput) {
            live = true
            if (probeOutput.isNotEmpty()) engine.feedRemoteOutput(probeOutput.toString())
        }
        state.update {
            it.copy(isTerminalActive = true, activeShellCommand = command.substringAfterLast('/'))
        }
        return true
    }

    /** Called when the attached shell ends on its own. */
    private fun endSession(reason: String) {
        terminalAttempt++
        engine.detachSession()
        activeTerminalSession = null
        state.update { it.copy(isTerminalActive = false) }
        showNotice(reason)
    }

    /**
     * Shows a status line in the terminal itself, dimmed like a shell's own notices, and
     * keeps it in the UI state for the header.
     */
    private fun showNotice(message: String) {
        engine.feedRemoteOutput("\r\n\u001B[2m[$message]\u001B[0m\r\n")
        state.update { it.copy(terminalNotice = message) }
    }

    private fun closeQuietly(session: TerminalSession) {
        try {
            session.close()
        } catch (_: Exception) {
            // Already closed on the remote side.
        }
    }

    private fun isMissingExecutable(message: String): Boolean =
        MISSING_EXECUTABLE_MARKERS.any { message.contains(it, ignoreCase = true) }

    private companion object {
        /** Shells tried in order when the user does not pick one. */
        val DEFAULT_SHELLS = listOf("/bin/bash", "/bin/sh", "/busybox/sh")

        /** How long to wait for the runtime to report that a shell does not exist. */
        const val SHELL_PROBE_MS = 500L

        val MISSING_EXECUTABLE_MARKERS = listOf(
            "executable file not found",
            "no such file",
            "exit status 127",
            "OCI runtime exec failed",
        )
    }
}
