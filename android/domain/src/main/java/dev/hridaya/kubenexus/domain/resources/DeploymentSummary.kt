package dev.hridaya.kubenexus.domain.resources

/**
 * Read-only summary of an apps/v1 Deployment for list rendering.
 *
 * Deliberately lean: enough for a workload card (name, rollout progress,
 * images, age) without pulling the full spec/status graphs across the JNI
 * boundary.
 */
data class DeploymentSummary(
    override val id: String,
    override val name: String,
    override val namespace: String,
    val desiredReplicas: Int,
    val readyReplicas: Int,
    val availableReplicas: Int,
    val images: List<String>,
    override val creationTimestampMillis: Long,
    override val links: ObjectLinks = ObjectLinks(),
) : KubeObjectSummary
