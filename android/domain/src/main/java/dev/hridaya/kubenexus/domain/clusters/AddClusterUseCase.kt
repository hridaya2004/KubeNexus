package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class AddClusterUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(
        kubeconfigRaw: String,
        customName: String?,
        setAsActive: Boolean,
        limitedAccess: LimitedAccess? = null,
    ): Result<Cluster> =
        repository.addCluster(kubeconfigRaw, customName, setAsActive, limitedAccess)
}
