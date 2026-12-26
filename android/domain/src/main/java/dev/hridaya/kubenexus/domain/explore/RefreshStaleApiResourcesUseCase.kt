package dev.hridaya.kubenexus.domain.explore

import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Asks the cluster for its API resources once the cached list is older than kubectl keeps its own. */
class RefreshStaleApiResourcesUseCase @Inject constructor(
    private val exploreRepository: ExploreRepository,
) {
    suspend operator fun invoke(clusterId: String, nowMillis: Long) {
        val refreshedAt = exploreRepository.getLastRefreshedStream(clusterId).first()
        if (refreshedAt == null || nowMillis - refreshedAt > MAX_CACHE_AGE_MS) {
            exploreRepository.fetchApiResources(clusterId)
        }
    }

    private companion object {
        const val MAX_CACHE_AGE_MS = 6 * 60 * 60 * 1000L
    }
}
