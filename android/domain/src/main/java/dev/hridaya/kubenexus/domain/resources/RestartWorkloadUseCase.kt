package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * Has the cluster replace the Pods of a StatefulSet or DaemonSet, the way `kubectl rollout
 * restart` does: by noting the time in the Pod template.
 */
class RestartWorkloadUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit> {
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS)
        return resourceRepository.patch(
            clusterId,
            kind,
            namespace,
            name,
            """{"spec":{"template":{"metadata":{"annotations":{"kubectl.kubernetes.io/restartedAt":"$now"}}}}}""",
        )
    }
}
