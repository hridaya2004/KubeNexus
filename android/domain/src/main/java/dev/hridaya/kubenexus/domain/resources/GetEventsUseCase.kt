package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** The events about one object, newest first. */
class GetEventsUseCase(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<K8sEventSummary>> = resourceRepository.events(clusterId, type, namespace, name)
}
