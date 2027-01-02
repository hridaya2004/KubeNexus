package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** Holds a CronJob back from starting Jobs, or lets it start them again. */
class SetCronJobSuspendedUseCase(
    private val changes: ResourceChangeRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
        name: String,
        isSuspended: Boolean,
    ): Result<Unit> = changes.patch(
        clusterId,
        ResourceKinds.CronJobs,
        namespace,
        name,
        """{"spec":{"suspend":$isSuspended}}""",
    )
}
