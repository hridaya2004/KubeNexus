package dev.hridaya.kubenexus.domain.portforward

/** Closes every forward. Give a message when it was not the user's doing. */
class StopAllPortForwardsUseCase(
    private val repository: PortForwardSessionRepository,
) {
    operator fun invoke(message: String? = null) = repository.stopAll(message)
}
