package dev.hridaya.kubenexus.presentation.pods.detail

import android.content.res.Resources
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.pods.StartExecSessionUseCase
import dev.hridaya.kubenexus.domain.pods.TerminalListener
import dev.hridaya.kubenexus.domain.pods.TerminalSession
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.pods.components.terminal.GhosttyTerminalEngine
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Owns the interactive shell of a pod's detail screen: picks a shell the container can run,
 * wires the exec session to the terminal engine and reports progress through [state].
 */
internal class PodTerminalController(
    private val scope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
    private val engine: GhosttyTerminalEngine,
    private val startExecSession: StartExecSessionUseCase,
    private val state: MutableStateFlow<PodDetailUiState>,
    private val resources: Resources,
) {
    private var terminalJob: Job? = null

    /**
     * Incremented for every attach attempt and on stop. Session callbacks arrive on native
     * threads, possibly after a newer attempt began, and only act if their attempt is current.
     */
    @Volatile
    private var terminalAttempt = 0

    fun start(clusterId: String?, preferredShell: String? = null) {
        stop()
        val cid = clusterId ?: return
        val container =
            state.value.run { selectedContainer ?: podDetails?.containers?.firstOrNull()?.name }
        if (container == null) {
            showNotice(uiText(R.string.pods_the_pods_containers_havent_loaded))
            return
        }

        state.update {
            it.copy(
                isTerminalActive = true,
                activeShellCommand = preferredShell ?: "bash",
            )
        }
        showNotice(uiText(R.string.pods_attaching_to_container, container))

        terminalJob = scope.launch(dispatcherProvider.main) {
            val shells = (listOfNotNull(preferredShell) + DEFAULT_SHELLS).distinct()
            for ((index, shell) in shells.withIndex()) {
                if (runShell(cid, container, shell)) return@launch
                shells.getOrNull(index + 1)?.let { next ->
                    showNotice(uiText(R.string.pods_is_not_available_trying, shell, next))
                }
            }
            state.update { it.copy(isTerminalActive = false) }
            showNotice(uiText(R.string.pods_no_shell_found_in_container, container, shells.joinToString()))
        }
    }

    fun stop(notice: UiText? = uiText(R.string.pods_terminal_disconnected)) {
        val wasActive = state.value.isTerminalActive
        terminalJob?.cancel()
        terminalJob = null
        terminalAttempt++
        engine.detachSession()
        state.update { it.copy(isTerminalActive = false) }
        if (wasActive && notice != null) showNotice(notice)
    }

    /**
     * Runs [command] as the terminal's shell until it ends. Returns false if the container has no
     * such shell, which a slow connection reports only after the terminal was opened.
     */
    private suspend fun runShell(clusterId: String, container: String, command: String): Boolean {
        val attempt = ++terminalAttempt
        // Why the shell ended, or null if it does not exist. Completed from native callback threads.
        val ended = CompletableDeferred<UiText?>()
        // Held until the probe passes, so a failed shell's error never reaches the grid.
        val probeOutput = ByteArrayOutputStream()
        var isLive = false

        val sessionResult = startExecSession(
            clusterId = clusterId,
            container = state.value.run { ContainerRef(namespace, podName, container) },
            command = command,
            listener = object : TerminalListener {
                override fun onOutput(bytes: ByteArray) {
                    if (attempt != terminalAttempt) return
                    synchronized(probeOutput) {
                        if (isLive) engine.feedRemoteOutput(bytes) else probeOutput.write(bytes)
                    }
                }

                override fun onCommandNotFound() {
                    ended.complete(null)
                }

                override fun onError(message: String) {
                    ended.complete(uiText(R.string.pods_shell_error_named, message))
                }

                override fun onDone() {
                    ended.complete(uiText(R.string.pods_session_closed))
                }
            },
        )

        val session = when (sessionResult) {
            is Result.Success -> sessionResult.data
            is Result.Error -> {
                showNotice(uiText(R.string.pods_failed_to_start, command, sessionResult.error.message))
                return false
            }
        }

        try {
            // A missing shell is mostly reported by the runtime just after the stream opens.
            val isMissing = withTimeoutOrNull(SHELL_PROBE_MS) { ended.await() == null } == true
            val notice = if (isMissing) {
                null
            } else {
                engine.attachSession(session)
                synchronized(probeOutput) {
                    isLive = true
                    engine.feedRemoteOutput(probeOutput.toByteArray())
                }
                state.update {
                    it.copy(isTerminalActive = true, activeShellCommand = command.substringAfterLast('/'))
                }
                ended.await().also { engine.detachSession() }
            }
            if (notice != null) {
                state.update { it.copy(isTerminalActive = false) }
                showNotice(notice)
            }
            return notice != null
        } finally {
            closeQuietly(session)
        }
    }

    /**
     * Shows a status line in the terminal itself, dimmed like a shell's own notices, and
     * keeps it in the UI state for the header.
     */
    private fun showNotice(message: UiText) {
        engine.feedRemoteOutput("\r\n\u001B[2m[${message.resolve(resources)}]\u001B[0m\r\n")
        state.update { it.copy(terminalNotice = message) }
    }

    private fun closeQuietly(session: TerminalSession) {
        try {
            session.close()
        } catch (_: Exception) {
            // Already closed on the remote side.
        }
    }

    private companion object {
        /** Shells tried in order when the user does not pick one. */
        val DEFAULT_SHELLS = listOf("/bin/bash", "/bin/sh", "/busybox/sh")

        /** How long to wait for the runtime to report that a shell does not exist. */
        const val SHELL_PROBE_MS = 500L
    }
}
