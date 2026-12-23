package dev.hridaya.kubenexus.presentation.argocd

import dev.hridaya.kubenexus.domain.argocd.ApplicationDeployment
import dev.hridaya.kubenexus.domain.argocd.ApplicationSource
import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.SyncStatus

internal fun argoApplication(
    name: String = "guestbook",
    health: HealthStatus = HealthStatus.Healthy,
    sync: SyncStatus = SyncStatus.Synced,
    isSyncing: Boolean = false,
) = ArgoApplication(
    id = ArgoApplicationId("argocd", name),
    project = "default",
    health = health,
    sync = sync,
    isSyncing = isSyncing,
    sources = listOf(
        ApplicationSource("https://github.com/argoproj/argocd-example-apps.git", name, null, "HEAD"),
    ),
    createdAtMillis = null,
)

internal fun argoApplicationDetails(application: ArgoApplication = argoApplication()) =
    ArgoApplicationDetails(
        application = application,
        healthMessage = null,
        destinationCluster = "in-cluster",
        destinationNamespace = "default",
        isAutoSynced = false,
        revisions = listOf("41847a3fefff0a8686b088cb749e45dbdaa53f5c"),
        operation = null,
        resources = emptyList(),
        history = listOf(
            ApplicationDeployment(2, listOf("41847a3fefff0a8686b088cb749e45dbdaa53f5c"), null, "admin"),
            ApplicationDeployment(1, listOf("87c85df708e22c051ce40ca49c1ec702c3f4de08"), null, "admin"),
        ),
        conditions = emptyList(),
    )
