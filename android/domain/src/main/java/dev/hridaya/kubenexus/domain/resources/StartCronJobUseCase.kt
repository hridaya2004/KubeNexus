package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Runs a CronJob once, now, whatever its schedule. Returns the name of the Job that it started. */
class StartCronJobUseCase @Inject constructor(
    private val changes: ResourceChangeRepository,
) {
    suspend operator fun invoke(clusterId: String?, namespace: String, name: String): Result<String> =
        changes.startCronJob(clusterId, namespace, name)
}
