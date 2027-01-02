package dev.hridaya.kubenexus.domain.pods

import dev.hridaya.kubenexus.core.common.result.Result

/** Runs a command, usually a shell, in a container with a terminal attached. */
class StartExecSessionUseCase(private val podRepository: PodRepository) {
    suspend operator fun invoke(
        clusterId: String?,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession> =
        podRepository.startExecSession(clusterId, container, command, listener)
}
