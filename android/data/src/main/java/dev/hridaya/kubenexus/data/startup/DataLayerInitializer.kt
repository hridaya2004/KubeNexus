package dev.hridaya.kubenexus.data.startup

import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.data.clusters.PlaintextClusterMigration
import dev.hridaya.kubenexus.data.logcat.LogcatCollector
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Work the data layer starts once per process. The native runtime initializes in the background,
 * and any call that needs it waits for it.
 */
class DataLayerInitializer @Inject internal constructor(
    private val nativeBridge: KubeNexusNativeBridge,
    private val plaintextClusterMigration: PlaintextClusterMigration,
    private val logcatCollector: LogcatCollector,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) {
    fun initialize() {
        applicationScope.launch { nativeBridge.initialize() }
        logcatCollector.start()
        applicationScope.launch { plaintextClusterMigration.run() }
    }
}
