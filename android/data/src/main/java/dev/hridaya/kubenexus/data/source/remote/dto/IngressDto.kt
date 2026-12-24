package dev.hridaya.kubenexus.data.source.remote.dto

import kotlinx.serialization.Serializable

/** The list projection of an Ingress: its metadata and the Services it sends traffic to. */
@Serializable
internal data class IngressDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: IngressSpecDto = IngressSpecDto(),
) : KubeObjectDto

@Serializable
internal data class IngressSpecDto(
    val defaultBackend: IngressBackendDto? = null,
    val rules: List<IngressRuleDto> = emptyList(),
)

@Serializable
internal data class IngressRuleDto(val http: IngressHttpDto? = null)

@Serializable
internal data class IngressHttpDto(val paths: List<IngressPathDto> = emptyList())

@Serializable
internal data class IngressPathDto(val backend: IngressBackendDto? = null)

/** Without a [service], the backend is some other object. */
@Serializable
internal data class IngressBackendDto(val service: ObjectNameDto? = null)
