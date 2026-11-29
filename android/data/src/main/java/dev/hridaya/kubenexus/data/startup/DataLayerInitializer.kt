package dev.hridaya.kubenexus.data.startup

import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.repository.ClusterRepositoryImpl
import dev.hridaya.kubenexus.data.source.local.LogcatCollector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Work the data layer starts once per process. The native runtime initializes in the background,
 * and any call that needs it waits for it.
 */
class DataLayerInitializer @Inject constructor(
    private val nativeBridge: KubeNexusNativeBridge,
    private val clusterRepository: ClusterRepositoryImpl,
    private val logcatCollector: LogcatCollector,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) {
    fun initialize() {
        applicationScope.launch { nativeBridge.initialize() }
        logcatCollector.start()
        applicationScope.launch { clusterRepository.migratePlaintextClusters() }
    }
}
