package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** The pods an object runs. */
class GetRelatedPodsUseCase(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<Pod>> = resourceRepository.relatedPods(clusterId, type, namespace, name)
}
