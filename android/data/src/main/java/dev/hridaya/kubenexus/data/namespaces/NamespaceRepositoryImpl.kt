package dev.hridaya.kubenexus.data.namespaces

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.core.common.result.onSuccess
import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.source.local.dao.NamespaceDao
import dev.hridaya.kubenexus.data.source.local.entity.NamespaceEntity
import dev.hridaya.kubenexus.domain.namespaces.Namespace
import dev.hridaya.kubenexus.domain.namespaces.NamespaceRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal class NamespaceRepositoryImpl @Inject constructor(
    private val clusterCalls: ClusterCallRunner,
    private val nativeBridge: KubeNexusNativeBridge,
    private val namespaceDao: NamespaceDao,
    private val dispatcherProvider: DispatcherProvider,
) : NamespaceRepository {

    override fun observeNames(clusterId: String?): Flow<List<String>> {
        if (clusterId == null) return flowOf(DEFAULT_NAMESPACES)
        return namespaceDao.getNamespacesStream(clusterId).map { entities ->
            entities.map { it.name }.filter { it.isNotBlank() }.distinct().sorted()
                .ifEmpty { DEFAULT_NAMESPACES }
        }.flowOn(dispatcherProvider.io)
    }

    override suspend fun sync(clusterId: String?): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to sync namespaces") { cluster ->
            nativeBridge.listNamespaces(cluster.kubeconfig).onSuccess { namespaces ->
                val entities = namespaces
                    .filter { it.name.isNotBlank() }
                    .map { it.toEntity(cluster.id) }
                // An empty answer is more likely a restricted role than a
                // cluster without namespaces; keep what is cached.
                if (entities.isNotEmpty()) namespaceDao.syncNamespaces(cluster.id, entities)
            }.map { }
        }

    override suspend fun create(clusterId: String?, name: String): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to create namespace '$name'") { cluster ->
            nativeBridge.createNamespace(cluster.kubeconfig, name)
        }

    private fun Namespace.toEntity(clusterId: String) = NamespaceEntity(
        id = "${clusterId}_$name",
        clusterId = clusterId,
        name = name,
        status = status,
    )

    private companion object {
        /** Offered until the first sync, since every cluster has them. */
        val DEFAULT_NAMESPACES = listOf(K8sNames.DEFAULT_NAMESPACE, "kube-system")
    }
}
