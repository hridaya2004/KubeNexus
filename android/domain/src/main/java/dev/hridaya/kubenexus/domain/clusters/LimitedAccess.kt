package dev.hridaya.kubenexus.domain.clusters

import java.time.Duration

/**
 * What the service account made for KubeNexus may do besides viewing the cluster, and how long
 * its token is asked to last. The cluster may issue a shorter one.
 */
data class LimitedAccess(
    val canEdit: Boolean,
    /** The only namespace [canEdit] applies to; blank means all of them. */
    val editNamespace: String,
    val duration: Duration,
)
