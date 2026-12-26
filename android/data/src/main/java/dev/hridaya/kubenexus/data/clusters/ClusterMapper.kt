package dev.hridaya.kubenexus.data.clusters

import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.domain.clusters.Cluster

internal fun ClusterEntity.toDomain(encryptor: KubeconfigEncryptor): Cluster {
    val kubeconfig = encryptor.decryptOrEmpty(rawKubeconfig)

    return Cluster(
        id = id,
        name = name,
        serverUrl = serverUrl,
        areCredentialsUnavailable = rawKubeconfig.isNotBlank() && kubeconfig.isBlank(),
        shouldSkipTlsVerify = skipsTlsVerify(kubeconfig),
        contextName = contextName,
        userName = userName,
        namespace = namespace,
        isActive = isActive,
    )
}

/** Looks for the setting before parsing, as this runs for every cluster on every database change. */
private fun skipsTlsVerify(kubeconfig: String): Boolean =
    "insecure-skip-tls-verify" in kubeconfig &&
        runCatching { KubeconfigParser.parse(kubeconfig).shouldSkipTlsVerify }
            .getOrDefault(false)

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
