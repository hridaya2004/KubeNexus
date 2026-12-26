package dev.hridaya.kubenexus.domain.argocd

/** Names an application, which on most servers is always in the namespace of Argo CD itself. */
data class ArgoApplicationId(val namespace: String, val name: String)

/** Whether what runs is well, by Argo CD's own names. */
enum class HealthStatus { Healthy, Progressing, Degraded, Suspended, Missing, Unknown }

/** Whether what runs is what the source declares, by Argo CD's own names. */
enum class SyncStatus { Synced, OutOfSync, Unknown }

/** An application as a list shows it. */
data class ArgoApplication(
    val id: ArgoApplicationId,
    val project: String,
    val health: HealthStatus,
    val sync: SyncStatus,
    /** A sync or a rollback is running, or is about to. */
    val isSyncing: Boolean,
    val sources: List<ApplicationSource>,
    val createdAtMillis: Long?,
)

/** Where an application's manifests come from: a path in a Git repository, or a Helm chart. */
data class ApplicationSource(
    val repoUrl: String,
    val path: String?,
    val chart: String?,
    val targetRevision: String?,
)

/** Everything an application's own page shows. */
data class ArgoApplicationDetails(
    val application: ArgoApplication,
    val healthMessage: String?,
    /** The cluster and the namespace deployed to. */
    val destinationCluster: String,
    val destinationNamespace: String,
    /** Argo CD syncs on its own, which also rules out a rollback. */
    val isAutoSynced: Boolean,
    /** What was compared last, one revision for each source. */
    val revisions: List<String>,
    val operation: SyncOperation?,
    val resources: List<ManagedResource>,
    /** Newest first. */
    val history: List<ApplicationDeployment>,
    val conditions: List<ApplicationCondition>,
)

/** The sync that is running or ran last. */
data class SyncOperation(
    /** Running, Terminating, Succeeded, Failed or Error. */
    val phase: String,
    val message: String?,
    val startedBy: String?,
    val startedAtMillis: Long?,
    val finishedAtMillis: Long?,
) {
    val hasFailed: Boolean get() = phase == "Failed" || phase == "Error"
}

/** One object an application declares. */
data class ManagedResource(
    val group: String,
    val kind: String,
    val namespace: String,
    val name: String,
    val sync: SyncStatus,
    /** Null for a kind that Argo CD has no notion of health for, such as a ConfigMap. */
    val health: HealthStatus?,
    /** No longer declared, so a sync that prunes deletes it. */
    val needsPruning: Boolean,
)

/** One past sync, which a rollback can return to. */
data class ApplicationDeployment(
    val historyId: Long,
    val revisions: List<String>,
    val deployedAtMillis: Long?,
    val startedBy: String?,
)

/** Something Argo CD warns about, such as a source it cannot read. */
data class ApplicationCondition(
    val type: String,
    val message: String,
    val changedAtMillis: Long?,
)

enum class ApplicationRefresh {
    /** Compares with the source again. */
    Normal,

    /** Also renders the manifests again instead of taking them from the cache. */
    Hard,
}

data class SyncOptions(
    /** Deletes what is no longer declared. */
    val shouldPrune: Boolean = false,
    val isDryRun: Boolean = false,
    /** Deletes and creates again what cannot be changed in place. */
    val shouldForce: Boolean = false,
)

/** One object as it runs and as a sync would leave it, both as JSON. */
data class ArgoResourceDiff(
    /** Null when it does not exist yet. */
    val live: String?,
    /** Null when it is no longer declared. */
    val desired: String?,
)
