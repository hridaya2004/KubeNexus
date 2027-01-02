package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** Sets how many Pods an object with a `spec.replicas`, such as a StatefulSet, should run. */
class ScaleWorkloadUseCase(
    private val changes: ResourceChangeRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        replicas: Int,
    ): Result<Unit> =
        changes.patch(clusterId, kind, namespace, name, """{"spec":{"replicas":$replicas}}""")
}
