package dev.hridaya.kubenexus.domain.resources

/** An [event] in the list of all that happens in a cluster, under the [name] of the object it is about. */
data class EventSummary(
    override val id: String,
    override val name: String,
    override val namespace: String,
    /** The API group of the object the event is about. */
    val involvedGroup: String,
    val event: K8sEventSummary,
) : KubeObjectSummary {
    override val creationTimestampMillis: Long? get() = event.lastTimestampMillis
}
