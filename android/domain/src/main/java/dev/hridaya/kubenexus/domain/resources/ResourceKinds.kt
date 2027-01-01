package dev.hridaya.kubenexus.domain.resources

/** The resource kinds the app models. */
object ResourceKinds {

    val Pods = ResourceKind(
        ResourceType(group = "", version = "v1", plural = "pods", kind = "Pod"),
        Pod::class,
        PodDetails::class,
    )

    val Deployments = ResourceKind(
        ResourceType(group = "apps", version = "v1", plural = "deployments", kind = "Deployment"),
        DeploymentSummary::class,
        DeploymentDetails::class,
    )

    val Services = ResourceKind(
        ResourceType(group = "", version = "v1", plural = "services", kind = "Service"),
        ServiceSummary::class,
        ServiceDetails::class,
    )

    val Events = ResourceKind(
        ResourceType(group = "", version = "v1", plural = "events", kind = "Event"),
        EventSummary::class,
        K8sEventSummary::class,
    )

    /**
     * Declares a kind shown through the generic summary and details. The data layer pairs it
     * with a generic codec.
     */
    fun generic(type: ResourceType, sensitive: Boolean = false) = GenericKind(type, sensitive)

    val ConfigMaps = generic(
        ResourceType(group = "", version = "v1", plural = "configmaps", kind = "ConfigMap"),
    )

    val Secrets = generic(
        ResourceType(group = "", version = "v1", plural = "secrets", kind = "Secret"),
        sensitive = true,
    )

    val Namespaces = generic(
        ResourceType(
            group = "",
            version = "v1",
            plural = "namespaces",
            kind = "Namespace",
            isNamespaced = false,
        ),
    )

    val Nodes = generic(
        ResourceType(
            group = "",
            version = "v1",
            plural = "nodes",
            kind = "Node",
            isNamespaced = false,
        ),
    )

    val ReplicaSets = generic(
        ResourceType(group = "apps", version = "v1", plural = "replicasets", kind = "ReplicaSet"),
    )

    val StatefulSets = generic(
        ResourceType(group = "apps", version = "v1", plural = "statefulsets", kind = "StatefulSet"),
    )

    val DaemonSets = generic(
        ResourceType(group = "apps", version = "v1", plural = "daemonsets", kind = "DaemonSet"),
    )

    val Jobs = generic(
        ResourceType(group = "batch", version = "v1", plural = "jobs", kind = "Job"),
    )

    val CronJobs = generic(
        ResourceType(group = "batch", version = "v1", plural = "cronjobs", kind = "CronJob"),
    )

    val Ingresses = generic(
        ResourceType(
            group = "networking.k8s.io",
            version = "v1",
            plural = "ingresses",
            kind = "Ingress",
        ),
    )

    val PersistentVolumeClaims = generic(
        ResourceType(
            group = "",
            version = "v1",
            plural = "persistentvolumeclaims",
            kind = "PersistentVolumeClaim",
        ),
    )
}
