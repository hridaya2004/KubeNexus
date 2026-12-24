package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.source.remote.dto.ObjectMetaDto
import dev.hridaya.kubenexus.data.source.remote.dto.PodSpecDto
import dev.hridaya.kubenexus.domain.resources.ObjectLinks
import dev.hridaya.kubenexus.domain.resources.ObjectReference
import dev.hridaya.kubenexus.domain.resources.ResourceKinds

private const val REVISION = "deployment.kubernetes.io/revision"

internal fun ObjectMetaDto.toLinks() = ObjectLinks(
    uid = uid,
    ownerUids = ownerReferences.map { it.uid },
    revision = annotations[REVISION]?.toLongOrNull(),
)

/** Everything the pod's volumes, containers and image pulls name. */
internal fun PodSpecDto.references(): Set<ObjectReference> {
    val containers = initContainers + containers
    val sources = containers.flatMap { it.env }.mapNotNull { it.valueFrom }
    val imports = containers.flatMap { it.envFrom }
    val projected = volumes.flatMap { it.projected?.sources.orEmpty() }

    val configMaps = volumes.map { it.configMap?.name } +
            projected.map { it.configMap?.name } +
            sources.map { it.configMapKeyRef?.name } +
            imports.map { it.configMapRef?.name }
    val secrets = volumes.map { it.secret?.secretName } +
            projected.map { it.secret?.name } +
            sources.map { it.secretKeyRef?.name } +
            imports.map { it.secretRef?.name } +
            imagePullSecrets.map { it.name }
    val claims = volumes.map { it.persistentVolumeClaim?.claimName }

    return listOf(
        ResourceKinds.ConfigMaps to configMaps,
        ResourceKinds.Secrets to secrets,
        ResourceKinds.PersistentVolumeClaims to claims,
    ).flatMapTo(mutableSetOf()) { (kind, names) ->
        names.mapNotNull { it?.ifBlank { null } }.map { ObjectReference(kind.type, it) }
    }
}
