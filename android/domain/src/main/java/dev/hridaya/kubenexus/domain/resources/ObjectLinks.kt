package dev.hridaya.kubenexus.domain.resources

/** One object named by another in its namespace, which may not exist. */
data class ObjectReference(val type: ResourceType, val name: String)

/**
 * What an object says about the others it belongs with, read from the list it came in. Never
 * holds a value of a ConfigMap, a Secret or a variable.
 */
data class ObjectLinks(
    val uid: String? = null,
    val ownerUids: List<String> = emptyList(),
    /** Which rollout of its Deployment a ReplicaSet belongs to, the newest being the highest. */
    val revision: Long? = null,
    /** Only a pod's, which is what a Service selects by. */
    val labels: Map<String, String> = emptyMap(),
    /** The labels a Service sends traffic to; empty when it selects nothing. */
    val selector: Map<String, String> = emptyMap(),
    /** The Services an Ingress sends traffic to. */
    val backends: Set<String> = emptySet(),
    /** The configuration and storage a pod reads. */
    val uses: Set<ObjectReference> = emptySet(),
)
