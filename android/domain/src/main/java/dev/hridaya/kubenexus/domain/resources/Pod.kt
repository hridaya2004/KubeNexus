package dev.hridaya.kubenexus.domain.resources

enum class PodStatus { RUNNING, PENDING, COMPLETED, FAILED, CRASH_LOOP, UNKNOWN }

data class Pod(
    override val id: String,
    override val name: String,
    override val namespace: String,
    val status: PodStatus = PodStatus.RUNNING,
    val readyContainers: Int = 0,
    val totalContainers: Int = 0,
    val restarts: Int = 0,
    override val creationTimestampMillis: Long? = null,
    val ip: String? = null,
    val node: String? = null,
    val image: String? = null,
    /**
     * Named container ports (name to port number) across the pod's containers, used to
     * resolve a Service's named targetPort. Only populated from live API responses.
     */
    val namedContainerPorts: Map<String, Int> = emptyMap(),
    /** The pod's regular containers. Only populated from live API responses. */
    val containerNames: List<String> = emptyList(),
    override val links: ObjectLinks = ObjectLinks(),
) : KubeObjectSummary {
    val areAllContainersReady: Boolean
        get() = totalContainers > 0 && readyContainers == totalContainers
}
