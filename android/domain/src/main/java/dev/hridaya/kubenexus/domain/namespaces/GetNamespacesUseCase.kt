package dev.hridaya.kubenexus.domain.namespaces

import kotlinx.coroutines.flow.Flow

/** The cached namespace names of a cluster, sorted. */
class GetNamespacesUseCase(
    private val namespaceRepository: NamespaceRepository,
) {
    operator fun invoke(clusterId: String?): Flow<List<String>> =
        namespaceRepository.observeNames(clusterId)
}
