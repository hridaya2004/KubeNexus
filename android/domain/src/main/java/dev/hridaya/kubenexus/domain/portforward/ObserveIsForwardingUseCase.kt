package dev.hridaya.kubenexus.domain.portforward

import kotlinx.coroutines.flow.StateFlow

/** True while any forward is open or being opened, which is as long as the app must stay alive. */
class ObserveIsForwardingUseCase(
    private val repository: PortForwardSessionRepository,
) {
    operator fun invoke(): StateFlow<Boolean> = repository.isForwarding
}
