package dev.hridaya.kubenexus.domain.explore

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceType
import javax.inject.Inject

class GetResourceSchemaUseCase @Inject constructor(
    private val exploreRepository: ExploreRepository,
) {
    suspend operator fun invoke(clusterId: String?, type: ResourceType): Result<SchemaNode> =
        exploreRepository.resourceSchema(clusterId, type)
}
