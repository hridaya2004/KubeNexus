package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** Keeps new Pods off a Node, or lets them onto it again. Pods already there stay. */
class SetNodeCordonedUseCase(
    private val changes: ResourceChangeRepository,
) {
    suspend operator fun invoke(clusterId: String?, name: String, isCordoned: Boolean): Result<Unit> =
        changes.patch(
            clusterId,
            ResourceKinds.Nodes,
            namespace = "",
            name,
            """{"spec":{"unschedulable":$isCordoned}}""",
        )
}
