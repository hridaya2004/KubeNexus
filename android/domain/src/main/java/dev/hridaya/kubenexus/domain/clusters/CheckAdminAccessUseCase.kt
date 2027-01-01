package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Whether a kubeconfig that is not saved yet has full control of its cluster. */
class CheckAdminAccessUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(kubeconfigRaw: String): Result<Boolean> =
        repository.hasAdminAccess(kubeconfigRaw)
}
