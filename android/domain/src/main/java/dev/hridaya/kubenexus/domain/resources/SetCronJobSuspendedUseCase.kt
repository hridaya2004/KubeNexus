package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Holds a CronJob back from starting Jobs, or lets it start them again. */
class SetCronJobSuspendedUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
        name: String,
        isSuspended: Boolean,
    ): Result<Unit> = resourceRepository.patch(
        clusterId,
        ResourceKinds.CronJobs,
        namespace,
        name,
        """{"spec":{"suspend":$isSuspended}}""",
    )
}
