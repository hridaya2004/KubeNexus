package dev.hridaya.kubenexus.domain.repository

import dev.hridaya.kubenexus.domain.model.NamespaceFilter
import kotlinx.coroutines.flow.Flow

/**
 * The namespace filter of each cluster, shared by every resource kind's list. Pins and the
 * system-namespace switch are stored; the selection lasts until the app process ends.
 */
interface NamespaceFilterRepository {

    fun observe(clusterId: String?): Flow<NamespaceFilter>

    /** Replaces the selection; an empty set selects every namespace. */
    fun select(clusterId: String?, namespaces: Set<String>)

    suspend fun setPinned(clusterId: String?, namespace: String, pinned: Boolean)

    suspend fun setShowSystem(clusterId: String?, show: Boolean)
}
