package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.util.K8sNames
import java.time.Instant

data class Cluster(
    val id: String,
    val name: String,
    val serverUrl: String,
    val contextName: String,
    val userName: String = "",
    val namespace: String = K8sNames.DEFAULT_NAMESPACE,
    val isActive: Boolean = false,
    /**
     * The stored credentials exist but can no longer be decrypted on this device, e.g. the
     * Keystore key was lost. The cluster has to be added again.
     */
    val areCredentialsUnavailable: Boolean = false,
    /** The kubeconfig says to accept any certificate from the server. */
    val shouldSkipTlsVerify: Boolean = false,
    /** When the kubeconfig's token stops working; null when it does not say. */
    val accessExpiresAt: Instant? = null,
) {
    companion object {
        /**
         * Largest kubeconfig accepted, in UTF-8 bytes. Real kubeconfigs are kilobytes even with
         * many contexts and embedded certificates, and the encrypted copy is stored in a single
         * database row that has to fit in SQLite's 2 MB cursor window when it is read back.
         */
        const val MAX_KUBECONFIG_BYTES = 1024 * 1024
    }
}
