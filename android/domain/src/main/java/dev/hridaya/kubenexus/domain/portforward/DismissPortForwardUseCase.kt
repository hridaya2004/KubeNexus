package dev.hridaya.kubenexus.domain.portforward

/** Removes a stopped port-forward from the list. */
class DismissPortForwardUseCase(
    private val repository: PortForwardSessionRepository,
) {
    operator fun invoke(handleId: String) = repository.dismiss(handleId)
}
