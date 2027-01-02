package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** Describes one object, including its best-effort events. */
class DescribeResourceUseCase(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun <D : Any> invoke(
        clusterId: String?,
        kind: ResourceKind<*, D>,
        namespace: String,
        name: String,
    ): Result<D> = resourceRepository.describe(clusterId, kind, namespace, name)
}
