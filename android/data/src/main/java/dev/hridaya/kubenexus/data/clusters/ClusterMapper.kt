package dev.hridaya.kubenexus.data.clusters

import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.domain.clusters.Cluster

internal fun ClusterEntity.toDomain(encryptor: KubeconfigEncryptor): Cluster {
    val kubeconfig = encryptor.decryptOrEmpty(rawKubeconfig)
    val parsed = parseIfNeeded(kubeconfig)

    return Cluster(
        id = id,
        name = name,
        serverUrl = serverUrl,
        areCredentialsUnavailable = rawKubeconfig.isNotBlank() && kubeconfig.isBlank(),
        shouldSkipTlsVerify = parsed?.shouldSkipTlsVerify == true,
        accessExpiresAt = parsed?.tokenExpiresAt,
        contextName = contextName,
        userName = userName,
        namespace = namespace,
        isActive = isActive,
    )
}

/**
 * Looks for the TLS setting or a JWT ("eyJ") before parsing, as this runs for every cluster on
 * every database change.
 */
private fun parseIfNeeded(kubeconfig: String): ParsedKubeconfig? =
    if ("insecure-skip-tls-verify" in kubeconfig || "eyJ" in kubeconfig) {
        runCatching { KubeconfigParser.parse(kubeconfig) }.getOrNull()
    } else {
        null
    }

/** The kubeconfig is not part of the domain model, so it is passed in to be stored encrypted. */
internal fun Cluster.toEntity(
    rawKubeconfig: String,
    encryptor: KubeconfigEncryptor,
    createdAt: Long,
): ClusterEntity = ClusterEntity(
    id = id,
    name = name,
    serverUrl = serverUrl,
    rawKubeconfig = encryptor.encrypt(rawKubeconfig),
    contextName = contextName,
    userName = userName,
    namespace = namespace,
    isActive = isActive,
    createdAt = createdAt,
)
