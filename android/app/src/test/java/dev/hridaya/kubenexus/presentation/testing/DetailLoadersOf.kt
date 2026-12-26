package dev.hridaya.kubenexus.presentation.testing

import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GetEventsUseCase
import dev.hridaya.kubenexus.domain.resources.GetRelatedPodsUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.resources.detail.DetailLoaders
import kotlinx.coroutines.CoroutineDispatcher

/** Reads the details of the objects in [resources] on the test's [dispatcher]. */
fun detailLoadersOf(
    dispatcher: CoroutineDispatcher,
    resources: ResourceRepository,
    activeCluster: ActiveCluster = activeClusterOf(dispatcher),
    network: NetworkMonitor = FakeNetworkMonitor(),
) = DetailLoaders(
    activeCluster = activeCluster,
    describeResource = DescribeResourceUseCase(resources),
    observeResources = ObserveResourcesUseCase(resources),
    getEvents = GetEventsUseCase(resources),
    getRelatedPods = GetRelatedPodsUseCase(resources),
    networkMonitor = network,
    dispatcherProvider = TestDispatcherProvider(dispatcher),
)
