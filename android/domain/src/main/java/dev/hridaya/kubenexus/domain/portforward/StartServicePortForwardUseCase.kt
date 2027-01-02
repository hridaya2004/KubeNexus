package dev.hridaya.kubenexus.domain.portforward

import dev.hridaya.kubenexus.core.common.result.Result

/** Opens a local port to a service port through the pod resolved for it. */
class StartServicePortForwardUseCase(
    private val repository: PortForwardSessionRepository,
) {
    suspend operator fun invoke(clusterId: String?, forward: ServiceForward): Result<String> =
        repository.start(clusterId, forward)
}
