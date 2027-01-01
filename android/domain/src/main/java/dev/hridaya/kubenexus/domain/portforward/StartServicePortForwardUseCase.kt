package dev.hridaya.kubenexus.domain.portforward

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Opens a local port to a service port through the pod resolved for it. */
class StartServicePortForwardUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    suspend operator fun invoke(clusterId: String?, forward: ServiceForward): Result<String> =
        repository.start(clusterId, forward)
}
