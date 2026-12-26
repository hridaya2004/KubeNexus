package dev.hridaya.kubenexus.data.source.remote.dto

import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.domain.namespaces.Namespace
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Typed views over the verbatim Kubernetes JSON returned by the Go core's
 * generic resource methods (`listJSON`, `getJSON`).
 *
 * JSON crosses the bridge because Gomobile cannot bind maps, slices of structs or
 * nested objects.
 *
 * Every property carries a default so that a field the cluster omits, or a field
 * added by a newer Kubernetes version, cannot fail decoding. Unknown keys are
 * ignored by the `K8sJson`
 * configuration; the corresponding strict-decode test guards against Go and
 * Kotlin drifting apart.
 */

/**
 * Any decoded Kubernetes object. The generic resource code needs only its
 * metadata; everything else is the kind's own business.
 */
internal interface KubeObjectDto {
    val metadata: ObjectMetaDto
}

/**
 * The `items` of any Kubernetes list response, decoded with the item serializer
 * of the kind being listed. One envelope serves every kind, so no per-kind
 * `*ListDto` is needed for new resources.
 */
@Serializable
internal data class K8sListDto<T>(
    val metadata: ListMetaDto = ListMetaDto(),
    val items: List<T> = emptyList(),
)

@Serializable
internal data class ObjectMetaDto(
    val name: String = "",
    val namespace: String = "",
    val uid: String? = null,
    val resourceVersion: String? = null,
    val creationTimestamp: String? = null,
    val labels: Map<String, String> = emptyMap(),
    val annotations: Map<String, String> = emptyMap(),
    val ownerReferences: List<OwnerReferenceDto> = emptyList(),
) {
    val namespaceOrDefault: String get() = namespace.ifBlank { K8sNames.DEFAULT_NAMESPACE }
}

@Serializable
internal data class OwnerReferenceDto(val uid: String = "")

/** An object read only for its metadata. */
@Serializable
internal data class MetadataOnlyDto(val metadata: ObjectMetaDto = ObjectMetaDto())

@Serializable
internal data class ListMetaDto(
    val resourceVersion: String? = null,
    // `continue` is a Kotlin keyword, so the property is renamed.
    @SerialName("continue")
    val continueToken: String? = null,
)

@Serializable
internal data class ContainerDto(
    val name: String = "",
    val image: String = "",
    val ports: List<ContainerPortDto> = emptyList(),
    val env: List<EnvVarDto> = emptyList(),
    val envFrom: List<EnvFromDto> = emptyList(),
)

/** Names another object; an unnamed one decodes to a blank name. */
@Serializable
internal data class ObjectNameDto(val name: String = "")

/** Leaves out the variable's own value, which may be a credential. */
@Serializable
internal data class EnvVarDto(val valueFrom: EnvVarSourceDto? = null)

@Serializable
internal data class EnvVarSourceDto(
    val configMapKeyRef: ObjectNameDto? = null,
    val secretKeyRef: ObjectNameDto? = null,
)

@Serializable
internal data class EnvFromDto(
    val configMapRef: ObjectNameDto? = null,
    val secretRef: ObjectNameDto? = null,
)

@Serializable
internal data class ContainerPortDto(
    val name: String? = null,
    val containerPort: Int = 0,
    val protocol: String? = null,
)

@Serializable
internal data class ContainerStateRunningDto(
    val startedAt: String? = null,
)

@Serializable
internal data class ContainerStateWaitingDto(
    val reason: String? = null,
    val message: String? = null,
)

@Serializable
internal data class ContainerStateTerminatedDto(
    val exitCode: Int = 0,
    val reason: String? = null,
    val message: String? = null,
)

@Serializable
internal data class ContainerStateDto(
    val running: ContainerStateRunningDto? = null,
    val waiting: ContainerStateWaitingDto? = null,
    val terminated: ContainerStateTerminatedDto? = null,
)

@Serializable
internal data class ContainerStatusDto(
    val name: String = "",
    val image: String = "",
    val ready: Boolean = false,
    val restartCount: Int = 0,
    val started: Boolean? = null,
    val state: ContainerStateDto? = null,
)

@Serializable
internal data class VolumeDto(
    val name: String = "",
    val configMap: ObjectNameDto? = null,
    val secret: SecretVolumeDto? = null,
    val persistentVolumeClaim: ClaimVolumeDto? = null,
    val projected: ProjectedVolumeDto? = null,
)

@Serializable
internal data class SecretVolumeDto(val secretName: String = "")

@Serializable
internal data class ClaimVolumeDto(val claimName: String = "")

@Serializable
internal data class ProjectedVolumeDto(val sources: List<ProjectedSourceDto> = emptyList())

@Serializable
internal data class ProjectedSourceDto(
    val configMap: ObjectNameDto? = null,
    val secret: ObjectNameDto? = null,
)

@Serializable
internal data class PodSpecDto(
    val nodeName: String? = null,
    val restartPolicy: String? = null,
    val containers: List<ContainerDto> = emptyList(),
    val initContainers: List<ContainerDto> = emptyList(),
    val volumes: List<VolumeDto> = emptyList(),
    val imagePullSecrets: List<ObjectNameDto> = emptyList(),
)

@Serializable
internal data class PodConditionDto(
    val type: String = "",
    val status: String = "",
    val lastTransitionTime: String? = null,
    val reason: String? = null,
    val message: String? = null,
)

@Serializable
internal data class PodStatusDto(
    val phase: String = "",
    val reason: String? = null,
    val message: String? = null,
    val podIP: String? = null,
    val hostIP: String? = null,
    val startTime: String? = null,
    val conditions: List<PodConditionDto> = emptyList(),
    val containerStatuses: List<ContainerStatusDto> = emptyList(),
    val initContainerStatuses: List<ContainerStatusDto> = emptyList(),
)

@Serializable
internal data class PodDto(
    val apiVersion: String? = null,
    val kind: String? = null,
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: PodSpecDto = PodSpecDto(),
    val status: PodStatusDto = PodStatusDto(),
) : KubeObjectDto

@Serializable
internal data class NamespaceStatusDto(
    val phase: String = "",
)

@Serializable
internal data class NamespaceDto(
    val apiVersion: String? = null,
    val kind: String? = null,
    val metadata: ObjectMetaDto = ObjectMetaDto(),
    val status: NamespaceStatusDto = NamespaceStatusDto(),
)

internal fun NamespaceDto.toNamespace(): Namespace = Namespace(
    name = metadata.name,
    status = status.phase.ifBlank { "Active" },
)

@Serializable
internal data class NamespaceListDto(
    val apiVersion: String? = null,
    val kind: String? = null,
    val metadata: ListMetaDto = ListMetaDto(),
    val items: List<NamespaceDto> = emptyList(),
)

@Serializable
internal data class EventDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val type: String = "Normal",
    val reason: String = "",
    val message: String = "",
    val count: Int = 0,
    val firstTimestamp: String? = null,
    val lastTimestamp: String? = null,
    val eventTime: String? = null,
    val involvedObject: InvolvedObjectDto = InvolvedObjectDto(),
) : KubeObjectDto

@Serializable
internal data class InvolvedObjectDto(
    val kind: String = "",
    val name: String = "",
    val apiVersion: String = "",
) {
    val group: String get() = apiVersion.substringBeforeLast('/', "")
}

@Serializable
internal data class EventListDto(
    val apiVersion: String? = null,
    val kind: String? = null,
    val metadata: ListMetaDto = ListMetaDto(),
    val items: List<EventDto> = emptyList(),
)
