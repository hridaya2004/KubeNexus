package dev.hridaya.kubenexus.domain.resources

/** API groups served by Kubernetes itself; any other group is a custom resource's. */
val BUILT_IN_API_GROUPS = setOf(
    "", "apps", "batch", "autoscaling", "policy", "extensions",
    "admissionregistration.k8s.io", "apiextensions.k8s.io", "apiregistration.k8s.io",
    "authentication.k8s.io", "authorization.k8s.io", "certificates.k8s.io",
    "coordination.k8s.io", "discovery.k8s.io", "events.k8s.io",
    "flowcontrol.apiserver.k8s.io", "internal.apiserver.k8s.io", "networking.k8s.io",
    "node.k8s.io", "rbac.authorization.k8s.io", "resource.k8s.io", "scheduling.k8s.io",
    "storage.k8s.io", "metrics.k8s.io",
)

private val DEPLOYMENTS = ResourceType("apps", "v1", "deployments", "Deployment")
private val REPLICA_SETS = ResourceType("apps", "v1", "replicasets", "ReplicaSet")
private val STATEFUL_SETS = ResourceType("apps", "v1", "statefulsets", "StatefulSet")
private val DAEMON_SETS = ResourceType("apps", "v1", "daemonsets", "DaemonSet")
private val JOBS = ResourceType("batch", "v1", "jobs", "Job")
private val CRON_JOBS = ResourceType("batch", "v1", "cronjobs", "CronJob")

/** The kinds of Kubernetes itself that create pods. */
val WORKLOAD_TYPES = listOf(DEPLOYMENTS, REPLICA_SETS, STATEFUL_SETS, DAEMON_SETS, JOBS, CRON_JOBS)

/**
 * The kinds that may sit between an object of this type and its pods, empty when it owns pods
 * itself, or null when it is not something that owns pods.
 */
val ResourceType.podIntermediates: List<ResourceType>?
    get() = when {
        !isNamespaced -> null
        group == "apps" || group == "batch" -> when (kind) {
            REPLICA_SETS.kind, STATEFUL_SETS.kind, DAEMON_SETS.kind, JOBS.kind -> emptyList()
            CRON_JOBS.kind -> listOf(JOBS)
            DEPLOYMENTS.kind -> listOf(REPLICA_SETS)
            else -> null
        }

        // A custom resource's operator may create any workload on its behalf.
        group !in BUILT_IN_API_GROUPS -> WORKLOAD_TYPES

        else -> null
    }

/** Whether to offer the pods of an object of this type: it owns some, or may refer to some. */
val ResourceType.canLeadToPods: Boolean
    get() = podIntermediates != null || this == ResourceKinds.Ingresses.type
