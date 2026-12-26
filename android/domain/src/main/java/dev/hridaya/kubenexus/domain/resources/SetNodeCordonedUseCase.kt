package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Keeps new Pods off a Node, or lets them onto it again. Pods already there stay. */
class SetNodeCordonedUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(clusterId: String?, name: String, isCordoned: Boolean): Result<Unit> =
        resourceRepository.patch(
            clusterId,
            ResourceKinds.Nodes,
            namespace = "",
            name,
            """{"spec":{"unschedulable":$isCordoned}}""",
        )
}
