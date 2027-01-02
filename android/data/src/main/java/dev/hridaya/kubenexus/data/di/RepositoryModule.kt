package dev.hridaya.kubenexus.data.di

import dev.hridaya.kubenexus.data.argocd.ArgoCdRepositoryImpl
import dev.hridaya.kubenexus.data.clusters.ClusterRepositoryImpl
import dev.hridaya.kubenexus.data.deployments.DeploymentRepositoryImpl
import dev.hridaya.kubenexus.data.explore.ExploreRepositoryImpl
import dev.hridaya.kubenexus.data.favorites.FavoriteResourcesRepositoryImpl
import dev.hridaya.kubenexus.data.logcat.LogcatRepositoryImpl
import dev.hridaya.kubenexus.data.logs.LogPasteRepositoryImpl
import dev.hridaya.kubenexus.data.namespaces.NamespaceFilterRepositoryImpl
import dev.hridaya.kubenexus.data.namespaces.NamespaceRepositoryImpl
import dev.hridaya.kubenexus.data.pods.PodRepositoryImpl
import dev.hridaya.kubenexus.data.portforward.PortForwardSessionRepositoryImpl
import dev.hridaya.kubenexus.data.resources.ResourceChangeRepositoryImpl
import dev.hridaya.kubenexus.data.resources.ResourceRepositoryImpl
import dev.hridaya.kubenexus.data.settings.ThemePreferencesRepositoryImpl
import dev.hridaya.kubenexus.domain.argocd.ArgoCdRepository
import dev.hridaya.kubenexus.domain.clusters.ClusterRepository
import dev.hridaya.kubenexus.domain.deployments.DeploymentRepository
import dev.hridaya.kubenexus.domain.explore.ExploreRepository
import dev.hridaya.kubenexus.domain.favorites.FavoriteResourcesRepository
import dev.hridaya.kubenexus.domain.logcat.LogcatRepository
import dev.hridaya.kubenexus.domain.logs.LogPasteRepository
import dev.hridaya.kubenexus.domain.namespaces.NamespaceFilterRepository
import dev.hridaya.kubenexus.domain.namespaces.NamespaceRepository
import dev.hridaya.kubenexus.domain.pods.PodRepository
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionRepository
import dev.hridaya.kubenexus.domain.resources.ResourceChangeRepository
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import dev.hridaya.kubenexus.domain.settings.ThemePreferencesRepository
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal val repositoryModule = module {
    singleOf(::ClusterRepositoryImpl) bind ClusterRepository::class
    singleOf(::PodRepositoryImpl) bind PodRepository::class
    singleOf(::DeploymentRepositoryImpl) bind DeploymentRepository::class
    singleOf(::ResourceRepositoryImpl) bind ResourceRepository::class
    singleOf(::ResourceChangeRepositoryImpl) bind ResourceChangeRepository::class
    singleOf(::NamespaceRepositoryImpl) bind NamespaceRepository::class
    singleOf(::PortForwardSessionRepositoryImpl) bind PortForwardSessionRepository::class
    singleOf(::ExploreRepositoryImpl) bind ExploreRepository::class
    singleOf(::LogcatRepositoryImpl) bind LogcatRepository::class
    singleOf(::ThemePreferencesRepositoryImpl) bind ThemePreferencesRepository::class
    singleOf(::LogPasteRepositoryImpl) bind LogPasteRepository::class
    singleOf(::FavoriteResourcesRepositoryImpl) bind FavoriteResourcesRepository::class
    singleOf(::NamespaceFilterRepositoryImpl) bind NamespaceFilterRepository::class
    single { ArgoCdRepositoryImpl(get(argoCdPreferences), get(), get(), get()) } bind ArgoCdRepository::class
}
