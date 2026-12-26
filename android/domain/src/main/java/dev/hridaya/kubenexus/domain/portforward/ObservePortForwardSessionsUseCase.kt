package dev.hridaya.kubenexus.domain.portforward

import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** Every port-forward the app has open or has recently closed, on any cluster. */
class ObservePortForwardSessionsUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    operator fun invoke(): StateFlow<List<ActivePortForwardSession>> = repository.sessions
}
