package dev.hridaya.kubenexus.domain.portforward

import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** True while any forward is open or being opened, which is as long as the app must stay alive. */
class ObserveIsForwardingUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    operator fun invoke(): StateFlow<Boolean> = repository.isForwarding
}
