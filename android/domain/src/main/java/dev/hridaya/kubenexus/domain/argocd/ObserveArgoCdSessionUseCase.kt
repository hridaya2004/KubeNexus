package dev.hridaya.kubenexus.domain.argocd

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The Argo CD server the user is, or was last, signed in to. */
class ObserveArgoCdSessionUseCase @Inject constructor(
    private val repository: ArgoCdRepository,
) {
    operator fun invoke(): Flow<ArgoCdSession?> = repository.session
}
