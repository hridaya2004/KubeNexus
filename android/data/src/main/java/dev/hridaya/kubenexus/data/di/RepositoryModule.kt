package dev.hridaya.kubenexus.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.data.argocd.ArgoCdRepositoryImpl
import dev.hridaya.kubenexus.data.clusters.ClusterRepositoryImpl
import dev.hridaya.kubenexus.data.deployments.DeploymentRepositoryImpl
import dev.hridaya.kubenexus.data.explore.ExploreRepositoryImpl
import dev.hridaya.kubenexus.data.favourites.FavouriteResourcesRepositoryImpl
import dev.hridaya.kubenexus.data.logcat.DefaultLogcatLocalDataSource
import dev.hridaya.kubenexus.data.logcat.LogcatLocalDataSource
import dev.hridaya.kubenexus.data.logcat.LogcatRepositoryImpl
import dev.hridaya.kubenexus.data.logs.LogPasteRepositoryImpl
import dev.hridaya.kubenexus.data.namespaces.NamespaceFilterRepositoryImpl
import dev.hridaya.kubenexus.data.namespaces.NamespaceRepositoryImpl
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridge
import dev.hridaya.kubenexus.data.nativebridge.ArgoCdBridgeImpl
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridgeImpl
import dev.hridaya.kubenexus.data.network.ConnectivityNetworkMonitor
import dev.hridaya.kubenexus.data.pods.PodRepositoryImpl
import dev.hridaya.kubenexus.data.portforward.AndroidUndoWindow
import dev.hridaya.kubenexus.data.portforward.PortForwardSessionRepositoryImpl
import dev.hridaya.kubenexus.data.portforward.UndoWindow
import dev.hridaya.kubenexus.data.resources.ResourceRepositoryImpl
import dev.hridaya.kubenexus.data.security.AndroidKeystoreKubeconfigEncryptor
import dev.hridaya.kubenexus.data.settings.DataStoreThemePreferencesDataSource
import dev.hridaya.kubenexus.data.settings.ThemePreferencesLocalDataSource
import dev.hridaya.kubenexus.data.settings.ThemePreferencesRepositoryImpl
import dev.hridaya.kubenexus.domain.argocd.ArgoCdRepository
import dev.hridaya.kubenexus.domain.clusters.ClusterRepository
import dev.hridaya.kubenexus.domain.deployments.DeploymentRepository
import dev.hridaya.kubenexus.domain.explore.ExploreRepository
import dev.hridaya.kubenexus.domain.favourites.FavouriteResourcesRepository
import dev.hridaya.kubenexus.domain.logcat.LogcatRepository
import dev.hridaya.kubenexus.domain.logs.LogPasteRepository
import dev.hridaya.kubenexus.domain.namespaces.NamespaceFilterRepository
import dev.hridaya.kubenexus.domain.namespaces.NamespaceRepository
import dev.hridaya.kubenexus.domain.pods.PodRepository
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionRepository
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import dev.hridaya.kubenexus.domain.settings.ThemePreferencesRepository
import javax.inject.Singleton

/**
 * Ignore unused warnings.
 */
@Suppress("unused")
@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindClusterRepository(
        impl: ClusterRepositoryImpl,
    ): ClusterRepository

    @Binds
    @Singleton
    abstract fun bindPodRepository(
        impl: PodRepositoryImpl,
    ): PodRepository

    @Binds
    @Singleton
    abstract fun bindDeploymentRepository(
        impl: DeploymentRepositoryImpl,
    ): DeploymentRepository

    @Binds
    @Singleton
    abstract fun bindResourceRepository(
        impl: ResourceRepositoryImpl,
    ): ResourceRepository

    @Binds
    @Singleton
    abstract fun bindNamespaceRepository(
        impl: NamespaceRepositoryImpl,
    ): NamespaceRepository

    @Binds
    @Singleton
    abstract fun bindPortForwardSessionRepository(
        impl: PortForwardSessionRepositoryImpl,
    ): PortForwardSessionRepository

    @Binds
    @Singleton
    abstract fun bindExploreRepository(
        impl: ExploreRepositoryImpl,
    ): ExploreRepository

    @Binds
    @Singleton
    abstract fun bindLogcatRepository(
        impl: LogcatRepositoryImpl,
    ): LogcatRepository

    @Binds
    @Singleton
    abstract fun bindThemePreferencesRepository(
        impl: ThemePreferencesRepositoryImpl,
    ): ThemePreferencesRepository

    @Binds
    @Singleton
    abstract fun bindLogPasteRepository(
        impl: LogPasteRepositoryImpl,
    ): LogPasteRepository

    @Binds
    @Singleton
    abstract fun bindFavouriteResourcesRepository(
        impl: FavouriteResourcesRepositoryImpl,
    ): FavouriteResourcesRepository

    @Binds
    @Singleton
    abstract fun bindNamespaceFilterRepository(
        impl: NamespaceFilterRepositoryImpl,
    ): NamespaceFilterRepository

    @Binds
    @Singleton
    abstract fun bindArgoCdRepository(
        impl: ArgoCdRepositoryImpl,
    ): ArgoCdRepository

    @Binds
    @Singleton
    abstract fun bindThemePreferencesLocalDataSource(
        impl: DataStoreThemePreferencesDataSource,
    ): ThemePreferencesLocalDataSource

    @Binds
    @Singleton
    abstract fun bindLogcatLocalDataSource(
        impl: DefaultLogcatLocalDataSource,
    ): LogcatLocalDataSource

    @Binds
    abstract fun bindUndoWindow(
        impl: AndroidUndoWindow,
    ): UndoWindow

    @Binds
    @Singleton
    abstract fun bindNativeBridge(
        impl: KubeNexusNativeBridgeImpl,
    ): KubeNexusNativeBridge

    @Binds
    @Singleton
    abstract fun bindArgoCdBridge(
        impl: ArgoCdBridgeImpl,
    ): ArgoCdBridge

    @Binds
    @Singleton
    abstract fun bindNetworkMonitor(
        impl: ConnectivityNetworkMonitor,
    ): NetworkMonitor

    @Binds
    @Singleton
    abstract fun bindKubeconfigEncryptor(
        impl: AndroidKeystoreKubeconfigEncryptor,
    ): KubeconfigEncryptor
}
