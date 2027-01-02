package dev.hridaya.kubenexus.di

import dev.hridaya.kubenexus.domain.portforward.PortForwardKeepAlive
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.presentation.argocd.applications.ArgoApplicationsViewModel
import dev.hridaya.kubenexus.presentation.argocd.detail.ArgoApplicationViewModel
import dev.hridaya.kubenexus.presentation.argocd.login.ArgoCdLoginViewModel
import dev.hridaya.kubenexus.presentation.clusters.AddClusterViewModel
import dev.hridaya.kubenexus.presentation.clusters.ClustersViewModel
import dev.hridaya.kubenexus.presentation.create.CreateResourceViewModel
import dev.hridaya.kubenexus.presentation.deployments.detail.DeploymentDetailViewModel
import dev.hridaya.kubenexus.presentation.deployments.logs.DeploymentLogsViewModel
import dev.hridaya.kubenexus.presentation.explore.ExploreViewModel
import dev.hridaya.kubenexus.presentation.favorites.FavoritesViewModel
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.logcat.LogcatViewModel
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.namespaces.NamespaceResourcesViewModel
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailViewModel
import dev.hridaya.kubenexus.presentation.portforward.background.AndroidPortForwardKeepAlive
import dev.hridaya.kubenexus.presentation.portforward.background.PortForwardNotificationManager
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsViewModel
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.detail.DetailLoaders
import dev.hridaya.kubenexus.presentation.resources.detail.GenericDetailViewModel
import dev.hridaya.kubenexus.presentation.resources.edit.DataObjectEditorViewModel
import dev.hridaya.kubenexus.presentation.resources.edit.ManifestEditorViewModel
import dev.hridaya.kubenexus.presentation.resources.list.ResourceListViewModel
import dev.hridaya.kubenexus.presentation.services.detail.ServiceDetailViewModel
import dev.hridaya.kubenexus.presentation.services.detail.ServicePortForwardViewModel
import dev.hridaya.kubenexus.presentation.settings.SettingsViewModel
import dev.hridaya.kubenexus.presentation.widget.ArgoCdSource
import dev.hridaya.kubenexus.presentation.widget.ClusterPodsSource
import dev.hridaya.kubenexus.presentation.widget.ClusterUsageSource
import dev.hridaya.kubenexus.presentation.widget.WidgetUpdater
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** The view models and what they share. */
internal val appModule = module {
    includes(useCaseModule)

    singleOf(::CustomResourceCatalog)
    factoryOf(::DetailLoaders)
    factory {
        LogReader.Factory { scope, sources ->
            LogReader(scope, sources, get(), get(), get(), get(), get(), get(), get())
        }
    }
    singleOf(::PortForwardNotificationManager)
    factoryOf(::AndroidPortForwardKeepAlive) bind PortForwardKeepAlive::class

    singleOf(::ArgoCdSource)
    singleOf(::ClusterPodsSource)
    singleOf(::ClusterUsageSource)
    singleOf(::WidgetUpdater)

    viewModelOf(::AddClusterViewModel)
    viewModelOf(::ArgoApplicationViewModel)
    viewModelOf(::ArgoApplicationsViewModel)
    viewModelOf(::ArgoCdLoginViewModel)
    viewModelOf(::ClustersViewModel)
    viewModelOf(::CreateResourceViewModel)
    viewModelOf(::ExploreViewModel)
    viewModelOf(::FavoritesViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::LogcatViewModel)
    viewModelOf(::NamespaceResourcesViewModel)
    viewModelOf(::PortForwardSessionsViewModel)
    viewModelOf(::ResourceListViewModel)
    viewModelOf(::SettingsViewModel)

    // Koin tells parameters apart by type, so those with several strings are matched by position.
    viewModel { (name: String, namespace: String) ->
        DeploymentDetailViewModel(name, namespace, get(), get(), get(), get(), get(), get(), get())
    }
    viewModel { (name: String, namespace: String) ->
        DeploymentLogsViewModel(name, namespace, get(), get(), get(), get())
    }
    viewModel { (name: String, namespace: String) ->
        PodDetailViewModel(name, namespace, get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    viewModel { (name: String, namespace: String) ->
        ServiceDetailViewModel(name, namespace, get(), get(), get(), get())
    }
    viewModel { (name: String, namespace: String) ->
        ServicePortForwardViewModel(name, namespace, get(), get(), get(), get(), get(), get())
    }
    viewModel { (kind: GenericKind, namespace: String, name: String) ->
        GenericDetailViewModel(
            kind, namespace, name, get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
        )
    }
    viewModel { (kind: GenericKind, namespace: String?, name: String?) ->
        DataObjectEditorViewModel(kind, namespace, name, get(), get(), get(), get(), get(), get())
    }
    viewModel { (kind: GenericKind, namespace: String, name: String) ->
        ManifestEditorViewModel(kind, namespace, name, get(), get(), get(), get(), get())
    }
}
