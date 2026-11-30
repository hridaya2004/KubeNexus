package dev.hridaya.kubenexus.presentation.testing

import dev.hridaya.kubenexus.domain.model.NamespaceFilter
import dev.hridaya.kubenexus.domain.repository.NamespaceFilterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeNamespaceFilterRepository : NamespaceFilterRepository {

    val filter = MutableStateFlow(NamespaceFilter())

    override fun observe(clusterId: String?): Flow<NamespaceFilter> = filter

    override fun select(clusterId: String?, namespaces: Set<String>) {
        filter.update { it.copy(selected = namespaces) }
    }

    override suspend fun setPinned(clusterId: String?, namespace: String, pinned: Boolean) {
        filter.update { it.copy(pinned = if (pinned) it.pinned + namespace else it.pinned - namespace) }
    }

    override suspend fun setShowSystem(clusterId: String?, show: Boolean) {
        filter.update { it.copy(showSystem = show) }
    }
}
