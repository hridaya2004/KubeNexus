package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Sets how many Pods an object with a `spec.replicas`, such as a StatefulSet, should run. */
class ScaleWorkloadUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        replicas: Int,
    ): Result<Unit> =
        resourceRepository.patch(clusterId, kind, namespace, name, """{"spec":{"replicas":$replicas}}""")
}
