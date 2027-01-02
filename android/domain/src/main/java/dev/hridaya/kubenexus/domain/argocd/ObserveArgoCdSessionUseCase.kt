package dev.hridaya.kubenexus.domain.argocd

import kotlinx.coroutines.flow.Flow

/** The Argo CD server the user is, or was last, signed in to. */
class ObserveArgoCdSessionUseCase(
    private val repository: ArgoCdRepository,
) {
    operator fun invoke(): Flow<ArgoCdSession?> = repository.session
}
