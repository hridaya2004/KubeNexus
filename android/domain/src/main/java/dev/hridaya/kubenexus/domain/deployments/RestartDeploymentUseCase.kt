package dev.hridaya.kubenexus.domain.deployments

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.onSuccess
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceRepository

/**
 * Starts a rolling restart of a Deployment, then relists the
 * Deployments of its namespace. A failed refresh does not fail the restart.
 */
class RestartDeploymentUseCase(
    private val deploymentRepository: DeploymentRepository,
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
        name: String,
    ): Result<Unit> =
        deploymentRepository.restartDeployment(clusterId, namespace, name).onSuccess {
            resourceRepository.sync(
                clusterId,
                ResourceKinds.Deployments,
                NamespaceScope.Only(namespace),
            )
        }
}
