package dev.hridaya.kubenexus.domain.namespaces

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** The cached namespace names of a cluster, sorted. */
class GetNamespacesUseCase @Inject constructor(
    private val namespaceRepository: NamespaceRepository,
) {
    operator fun invoke(clusterId: String?): Flow<List<String>> =
        namespaceRepository.observeNames(clusterId)
}
