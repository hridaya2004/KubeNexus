package dev.hridaya.kubenexus.domain.pods

import dev.hridaya.kubenexus.core.common.result.Result

/** Usage for one pod, or null while the cluster has no sample of it. */
class GetPodMetricsUseCase(private val podRepository: PodRepository) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?> = podRepository.getSinglePodMetrics(clusterId, namespace, podName)
}
