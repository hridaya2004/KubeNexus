package dev.hridaya.kubenexus.domain.pods

import dev.hridaya.kubenexus.core.common.result.Result

/** The newest lines that a container wrote, now or in its run before the last restart. */
class GetPodLogsUseCase(private val podRepository: PodRepository) {
    suspend operator fun invoke(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
        isPrevious: Boolean,
    ): Result<String> = podRepository.getPodLogs(clusterId, container, tailLines, isPrevious)
}
