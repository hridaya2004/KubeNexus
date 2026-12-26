package dev.hridaya.kubenexus.domain.pods

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** The newest lines that a container wrote, now or in its run before the last restart. */
class GetPodLogsUseCase @Inject constructor(private val podRepository: PodRepository) {
    suspend operator fun invoke(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
        isPrevious: Boolean,
    ): Result<String> = podRepository.getPodLogs(clusterId, container, tailLines, isPrevious)
}
