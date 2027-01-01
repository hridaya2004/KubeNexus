package dev.hridaya.kubenexus.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.data.logcat.DefaultLogcatLocalDataSource
import dev.hridaya.kubenexus.data.logcat.LogcatLocalDataSource
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridge
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridgeImpl
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridgeImpl
import dev.hridaya.kubenexus.data.network.ConnectivityNetworkMonitor
import dev.hridaya.kubenexus.data.portforward.AndroidUndoWindow
import dev.hridaya.kubenexus.data.portforward.UndoWindow
import dev.hridaya.kubenexus.data.security.AndroidKeystoreKubeconfigEncryptor
import dev.hridaya.kubenexus.data.settings.DataStoreThemePreferencesDataSource
import dev.hridaya.kubenexus.data.settings.ThemePreferencesLocalDataSource
import javax.inject.Singleton

/** What the repositories are built on. */
@Module
@InstallIn(SingletonComponent::class)
internal interface DataSourceModule {

    @Binds
    @Singleton
    fun bindThemePreferencesLocalDataSource(impl: DataStoreThemePreferencesDataSource): ThemePreferencesLocalDataSource

    @Binds
    @Singleton
    fun bindLogcatLocalDataSource(impl: DefaultLogcatLocalDataSource): LogcatLocalDataSource

    @Binds
    fun bindUndoWindow(impl: AndroidUndoWindow): UndoWindow

    @Binds
    @Singleton
    fun bindNativeBridge(impl: KubeNexusNativeBridgeImpl): KubeNexusNativeBridge

    @Binds
    @Singleton
    fun bindArgoCdBridge(impl: ArgoCdBridgeImpl): ArgoCdBridge

    @Binds
    @Singleton
    fun bindNetworkMonitor(impl: ConnectivityNetworkMonitor): NetworkMonitor

    @Binds
    @Singleton
    fun bindKubeconfigEncryptor(impl: AndroidKeystoreKubeconfigEncryptor): KubeconfigEncryptor
}
