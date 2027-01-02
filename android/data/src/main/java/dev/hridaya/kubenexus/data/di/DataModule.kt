package dev.hridaya.kubenexus.data.di

import android.util.Log
import dev.hridaya.kubenexus.core.common.dispatcher.DefaultDispatcherProvider
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.clusters.ClusterConnectionTester
import dev.hridaya.kubenexus.data.clusters.PlaintextClusterMigration
import dev.hridaya.kubenexus.data.logcat.DefaultLogcatLocalDataSource
import dev.hridaya.kubenexus.data.logcat.LogcatCollector
import dev.hridaya.kubenexus.data.logcat.LogcatLocalDataSource
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridge
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridgeImpl
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridgeImpl
import dev.hridaya.kubenexus.data.nativebridge.NativeBridgeJsonParser
import dev.hridaya.kubenexus.data.network.ConnectivityNetworkMonitor
import dev.hridaya.kubenexus.data.portforward.AndroidUndoWindow
import dev.hridaya.kubenexus.data.portforward.PortForwardSessionManager
import dev.hridaya.kubenexus.data.portforward.UndoWindow
import dev.hridaya.kubenexus.data.resources.ResourceCodecRegistry
import dev.hridaya.kubenexus.data.security.AndroidKeystoreKubeconfigEncryptor
import dev.hridaya.kubenexus.data.settings.DataStoreThemePreferencesDataSource
import dev.hridaya.kubenexus.data.settings.ThemePreferencesLocalDataSource
import dev.hridaya.kubenexus.data.startup.DataLayerInitializer
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

private const val TAG = "$APP_LOG_TAG_PREFIX/ApplicationScope"

/** Everything the data layer provides. */
val dataModule = module {
    includes(storageModule, repositoryModule)

    single<DispatcherProvider> { DefaultDispatcherProvider() }
    // Lives as long as the process.
    single {
        CoroutineScope(
            SupervisorJob() + get<DispatcherProvider>().io +
                CoroutineExceptionHandler { _, throwable ->
                    Log.e(TAG, LogSanitizer.withStackTrace("Uncaught failure in the application scope", throwable))
                },
        )
    }
    factoryOf(::DataLayerInitializer)
    factoryOf(::PlaintextClusterMigration)

    singleOf(::NativeBridgeJsonParser)
    singleOf(::KubeNexusNativeBridgeImpl) bind KubeNexusNativeBridge::class
    singleOf(::ArgoCdBridgeImpl) bind ArgoCdBridge::class
    singleOf(::ConnectivityNetworkMonitor) bind NetworkMonitor::class
    singleOf(::AndroidKeystoreKubeconfigEncryptor) bind KubeconfigEncryptor::class

    factoryOf(::ClusterCallRunner)
    factoryOf(::ClusterConnectionTester)
    singleOf(::PortForwardSessionManager)
    factoryOf(::AndroidUndoWindow) bind UndoWindow::class
    singleOf(::DefaultLogcatLocalDataSource) bind LogcatLocalDataSource::class
    singleOf(::LogcatCollector)
    singleOf(::DataStoreThemePreferencesDataSource) bind ThemePreferencesLocalDataSource::class
    single { ResourceCodecRegistry(resourceCodecs) }
}
