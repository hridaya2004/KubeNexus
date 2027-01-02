package dev.hridaya.kubenexus.presentation.deployments.logs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.logs.LogSource

/** The logs of every container a Deployment runs, in one view. */
class DeploymentLogsViewModel(
    val deploymentName: String,
    val namespace: String,
    activeCluster: ActiveCluster,
    logReaders: LogReader.Factory,
    private val describeResource: DescribeResourceUseCase,
    private val listResources: ListResourcesUseCase,
) : ViewModel() {

    val logs = logReaders.create(viewModelScope) { clusterId ->
        listPods(clusterId).map(::sourcesOf)
    }

    init {
        activeCluster.recheck()
        logs.open()
    }

    private suspend fun listPods(clusterId: String?): Result<List<Pod>> =
        describeResource(clusterId, ResourceKinds.Deployments, namespace, deploymentName)
            .flatMap { details ->
                // An empty selector would list every pod in the namespace.
                if (details.selectorMatchLabels.isEmpty()) return Result.Success(emptyList())
                listResources(
                    clusterId = clusterId,
                    kind = ResourceKinds.Pods,
                    scope = NamespaceScope.Only(namespace),
                    matchLabels = details.selectorMatchLabels,
                )
            }

    private fun sourcesOf(pods: List<Pod>): List<LogSource> {
        val sources = pods.flatMap { pod ->
            val shortName = pod.name.substringAfterLast('-')
            if (pod.containerNames.size > 1) {
                pod.containerNames.map { LogSource(pod.container(it), "[$shortName/$it] ") }
            } else {
                listOf(LogSource(pod.container(pod.containerNames.firstOrNull()), "[$shortName] "))
            }
        }
        return sources.singleOrNull()?.let { listOf(it.copy(tag = "")) } ?: sources
    }

    private fun Pod.container(containerName: String?) =
        ContainerRef(this@DeploymentLogsViewModel.namespace, name, containerName)
}
