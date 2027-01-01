package dev.hridaya.kubenexus.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.hridaya.kubenexus.data.argocd.ArgoCdRepositoryImpl
import dev.hridaya.kubenexus.data.clusters.ClusterRepositoryImpl
import dev.hridaya.kubenexus.data.deployments.DeploymentRepositoryImpl
import dev.hridaya.kubenexus.data.explore.ExploreRepositoryImpl
import dev.hridaya.kubenexus.data.namespaces.NamespaceRepositoryImpl
import dev.hridaya.kubenexus.data.pods.PodRepositoryImpl
import dev.hridaya.kubenexus.data.portforward.PortForwardSessionRepositoryImpl
import dev.hridaya.kubenexus.data.resources.ResourceChangeRepositoryImpl
import dev.hridaya.kubenexus.data.resources.ResourceRepositoryImpl
import dev.hridaya.kubenexus.domain.argocd.ArgoCdRepository
import dev.hridaya.kubenexus.domain.clusters.ClusterRepository
import dev.hridaya.kubenexus.domain.deployments.DeploymentRepository
import dev.hridaya.kubenexus.domain.explore.ExploreRepository
import dev.hridaya.kubenexus.domain.namespaces.NamespaceRepository
import dev.hridaya.kubenexus.domain.pods.PodRepository
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionRepository
import dev.hridaya.kubenexus.domain.resources.ResourceChangeRepository
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import javax.inject.Singleton

/** The repositories backed by a cluster or an Argo CD server. */
@Module
@InstallIn(SingletonComponent::class)
internal interface RepositoryModule {

    @Binds
    @Singleton
    fun bindClusterRepository(impl: ClusterRepositoryImpl): ClusterRepository

    @Binds
    @Singleton
    fun bindPodRepository(impl: PodRepositoryImpl): PodRepository

    @Binds
    @Singleton
    fun bindDeploymentRepository(impl: DeploymentRepositoryImpl): DeploymentRepository

    @Binds
    @Singleton
    fun bindResourceRepository(impl: ResourceRepositoryImpl): ResourceRepository

    @Binds
    @Singleton
    fun bindResourceChangeRepository(impl: ResourceChangeRepositoryImpl): ResourceChangeRepository

    @Binds
    @Singleton
    fun bindNamespaceRepository(impl: NamespaceRepositoryImpl): NamespaceRepository

    @Binds
    @Singleton
    fun bindPortForwardSessionRepository(impl: PortForwardSessionRepositoryImpl): PortForwardSessionRepository

    @Binds
    @Singleton
    fun bindExploreRepository(impl: ExploreRepositoryImpl): ExploreRepository

    @Binds
    @Singleton
    fun bindArgoCdRepository(impl: ArgoCdRepositoryImpl): ArgoCdRepository
}
