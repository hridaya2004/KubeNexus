package dev.hridaya.kubenexus.domain.portforward

import dev.hridaya.kubenexus.core.common.result.Result

class StopPortForwardUseCase(
    private val repository: PortForwardSessionRepository,
) {
    suspend operator fun invoke(handleId: String): Result<Unit> = repository.stop(handleId)
}
