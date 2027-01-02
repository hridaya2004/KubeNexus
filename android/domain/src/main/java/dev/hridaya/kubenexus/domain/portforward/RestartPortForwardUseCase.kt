package dev.hridaya.kubenexus.domain.portforward

/** Reopens a stopped port-forward on the same local port and target. */
class RestartPortForwardUseCase(
    private val repository: PortForwardSessionRepository,
) {
    suspend operator fun invoke(handleId: String) = repository.restart(handleId)
}
