package dev.hridaya.kubenexus.di

import dev.hridaya.kubenexus.domain.argocd.CheckArgoCdServerUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationsUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoCdAccountInfoUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoResourceDiffUseCase
import dev.hridaya.kubenexus.domain.argocd.LoginToArgoCdUseCase
import dev.hridaya.kubenexus.domain.argocd.LoginToArgoCdWithSsoUseCase
import dev.hridaya.kubenexus.domain.argocd.LogoutOfArgoCdUseCase
import dev.hridaya.kubenexus.domain.argocd.ObserveArgoCdSessionUseCase
import dev.hridaya.kubenexus.domain.argocd.RollbackArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.TerminateArgoSyncUseCase
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.clusters.AddClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.CheckAdminAccessUseCase
import dev.hridaya.kubenexus.domain.clusters.CheckClusterHealthUseCase
import dev.hridaya.kubenexus.domain.clusters.ClearCachedDataUseCase
import dev.hridaya.kubenexus.domain.clusters.DeleteClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClusterInfoUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClustersUseCase
import dev.hridaya.kubenexus.domain.clusters.RefreshWorkloadsUseCase
import dev.hridaya.kubenexus.domain.clusters.SetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.TestClusterConnectionUseCase
import dev.hridaya.kubenexus.domain.clusters.UpdateClusterNameUseCase
import dev.hridaya.kubenexus.domain.create.CreateResourceUseCase
import dev.hridaya.kubenexus.domain.deployments.RestartDeploymentUseCase
import dev.hridaya.kubenexus.domain.deployments.ScaleDeploymentUseCase
import dev.hridaya.kubenexus.domain.explore.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.explore.GetApiResourcesUseCase
import dev.hridaya.kubenexus.domain.explore.GetResourceSchemaUseCase
import dev.hridaya.kubenexus.domain.explore.RefreshStaleApiResourcesUseCase
import dev.hridaya.kubenexus.domain.favorites.AddFavoriteResourceUseCase
import dev.hridaya.kubenexus.domain.favorites.MoveFavoriteResourceUseCase
import dev.hridaya.kubenexus.domain.favorites.ObserveFavoriteResourcesUseCase
import dev.hridaya.kubenexus.domain.favorites.RemoveFavoriteResourceUseCase
import dev.hridaya.kubenexus.domain.logcat.ClearLogcatUseCase
import dev.hridaya.kubenexus.domain.logcat.DumpLogcatUseCase
import dev.hridaya.kubenexus.domain.logcat.GetLogcatStreamUseCase
import dev.hridaya.kubenexus.domain.logs.DetectLogPasteServerUseCase
import dev.hridaya.kubenexus.domain.logs.ObserveLogPasteSettingsUseCase
import dev.hridaya.kubenexus.domain.logs.SaveLogPasteSettingsUseCase
import dev.hridaya.kubenexus.domain.logs.UploadLogsUseCase
import dev.hridaya.kubenexus.domain.namespaces.CreateNamespaceUseCase
import dev.hridaya.kubenexus.domain.namespaces.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.namespaces.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.namespaces.SelectNamespacesUseCase
import dev.hridaya.kubenexus.domain.namespaces.SetNamespacePinnedUseCase
import dev.hridaya.kubenexus.domain.namespaces.SetShowSystemNamespacesUseCase
import dev.hridaya.kubenexus.domain.pods.GetPodLogsUseCase
import dev.hridaya.kubenexus.domain.pods.GetPodMetricsUseCase
import dev.hridaya.kubenexus.domain.pods.StartExecSessionUseCase
import dev.hridaya.kubenexus.domain.pods.StreamPodLogsUseCase
import dev.hridaya.kubenexus.domain.portforward.DismissPortForwardUseCase
import dev.hridaya.kubenexus.domain.portforward.ObserveIsForwardingUseCase
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.ResolveServiceForwardTargetUseCase
import dev.hridaya.kubenexus.domain.portforward.RestartPortForwardUseCase
import dev.hridaya.kubenexus.domain.portforward.StartServicePortForwardUseCase
import dev.hridaya.kubenexus.domain.portforward.StopAllPortForwardsUseCase
import dev.hridaya.kubenexus.domain.portforward.StopPortForwardUseCase
import dev.hridaya.kubenexus.domain.resources.CreateDataObjectUseCase
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GetEditableManifestUseCase
import dev.hridaya.kubenexus.domain.resources.GetEventsUseCase
import dev.hridaya.kubenexus.domain.resources.GetNamespaceEventsUseCase
import dev.hridaya.kubenexus.domain.resources.GetRelatedPodsUseCase
import dev.hridaya.kubenexus.domain.resources.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveLastSyncedUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveLiveIssueUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.RestartWorkloadUseCase
import dev.hridaya.kubenexus.domain.resources.ScaleWorkloadUseCase
import dev.hridaya.kubenexus.domain.resources.SetCronJobSuspendedUseCase
import dev.hridaya.kubenexus.domain.resources.SetNodeCordonedUseCase
import dev.hridaya.kubenexus.domain.resources.StartCronJobUseCase
import dev.hridaya.kubenexus.domain.resources.SyncResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.UpdateDataObjectUseCase
import dev.hridaya.kubenexus.domain.resources.UpdateManifestUseCase
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.domain.settings.SetAmoledDarkUseCase
import dev.hridaya.kubenexus.domain.settings.SetDynamicColorUseCase
import dev.hridaya.kubenexus.domain.settings.SetThemeModeUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/** Registered here, so that `:domain` knows nothing of dependency injection. */
internal val useCaseModule = module {
    singleOf(::ActiveCluster)

    factoryOf(::CheckArgoCdServerUseCase)
    factoryOf(::GetArgoApplicationUseCase)
    factoryOf(::GetArgoApplicationsUseCase)
    factoryOf(::GetArgoCdAccountInfoUseCase)
    factoryOf(::GetArgoResourceDiffUseCase)
    factoryOf(::LoginToArgoCdUseCase)
    factoryOf(::LoginToArgoCdWithSsoUseCase)
    factoryOf(::LogoutOfArgoCdUseCase)
    factoryOf(::ObserveArgoCdSessionUseCase)
    factoryOf(::RollbackArgoApplicationUseCase)
    factoryOf(::SyncArgoApplicationUseCase)
    factoryOf(::TerminateArgoSyncUseCase)

    factoryOf(::AddClusterUseCase)
    factoryOf(::CheckAdminAccessUseCase)
    factoryOf(::CheckClusterHealthUseCase)
    factoryOf(::ClearCachedDataUseCase)
    factoryOf(::DeleteClusterUseCase)
    factoryOf(::GetActiveClusterUseCase)
    factoryOf(::GetClusterInfoUseCase)
    factoryOf(::GetClustersUseCase)
    factoryOf(::RefreshWorkloadsUseCase)
    factoryOf(::SetActiveClusterUseCase)
    factoryOf(::TestClusterConnectionUseCase)
    factoryOf(::UpdateClusterNameUseCase)

    factoryOf(::CreateResourceUseCase)

    factoryOf(::RestartDeploymentUseCase)
    factoryOf(::ScaleDeploymentUseCase)

    factoryOf(::ExplainResourceUseCase)
    factoryOf(::GetApiResourcesUseCase)
    factoryOf(::GetResourceSchemaUseCase)
    factoryOf(::RefreshStaleApiResourcesUseCase)

    factoryOf(::AddFavoriteResourceUseCase)
    factoryOf(::MoveFavoriteResourceUseCase)
    factoryOf(::ObserveFavoriteResourcesUseCase)
    factoryOf(::RemoveFavoriteResourceUseCase)

    factoryOf(::ClearLogcatUseCase)
    factoryOf(::DumpLogcatUseCase)
    factoryOf(::GetLogcatStreamUseCase)

    factoryOf(::DetectLogPasteServerUseCase)
    factoryOf(::ObserveLogPasteSettingsUseCase)
    factoryOf(::SaveLogPasteSettingsUseCase)
    factoryOf(::UploadLogsUseCase)

    factoryOf(::CreateNamespaceUseCase)
    factoryOf(::GetNamespacesUseCase)
    factoryOf(::ObserveNamespaceFilterUseCase)
    factoryOf(::SelectNamespacesUseCase)
    factoryOf(::SetNamespacePinnedUseCase)
    factoryOf(::SetShowSystemNamespacesUseCase)

    factoryOf(::GetPodLogsUseCase)
    factoryOf(::GetPodMetricsUseCase)
    factoryOf(::StartExecSessionUseCase)
    factoryOf(::StreamPodLogsUseCase)

    factoryOf(::DismissPortForwardUseCase)
    factoryOf(::ObserveIsForwardingUseCase)
    factoryOf(::ObservePortForwardSessionsUseCase)
    factoryOf(::ResolveServiceForwardTargetUseCase)
    factoryOf(::RestartPortForwardUseCase)
    factoryOf(::StartServicePortForwardUseCase)
    factoryOf(::StopAllPortForwardsUseCase)
    factoryOf(::StopPortForwardUseCase)

    factoryOf(::CreateDataObjectUseCase)
    factoryOf(::DeleteResourceUseCase)
    factoryOf(::DescribeResourceUseCase)
    factoryOf(::GetEditableManifestUseCase)
    factoryOf(::GetEventsUseCase)
    factoryOf(::GetNamespaceEventsUseCase)
    factoryOf(::GetRelatedPodsUseCase)
    factoryOf(::ListResourcesUseCase)
    factoryOf(::ObserveLastSyncedUseCase)
    factoryOf(::ObserveLiveIssueUseCase)
    factoryOf(::ObserveResourcesUseCase)
    factoryOf(::RestartWorkloadUseCase)
    factoryOf(::ScaleWorkloadUseCase)
    factoryOf(::SetCronJobSuspendedUseCase)
    factoryOf(::SetNodeCordonedUseCase)
    factoryOf(::StartCronJobUseCase)
    factoryOf(::SyncResourcesUseCase)
    factoryOf(::UpdateDataObjectUseCase)
    factoryOf(::UpdateManifestUseCase)

    factoryOf(::ObserveThemeSettingsUseCase)
    factoryOf(::SetAmoledDarkUseCase)
    factoryOf(::SetDynamicColorUseCase)
    factoryOf(::SetThemeModeUseCase)
}
