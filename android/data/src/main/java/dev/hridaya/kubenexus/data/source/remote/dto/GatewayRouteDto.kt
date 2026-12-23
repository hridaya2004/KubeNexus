package dev.hridaya.kubenexus.data.source.remote.dto

import kotlinx.serialization.Serializable

/** Any route of the Gateway API, read only for where it sends traffic. */
@Serializable
internal data class GatewayRouteDto(val spec: GatewayRouteSpecDto = GatewayRouteSpecDto())

@Serializable
internal data class GatewayRouteSpecDto(val rules: List<GatewayRouteRuleDto> = emptyList())

@Serializable
internal data class GatewayRouteRuleDto(val backendRefs: List<GatewayBackendRefDto> = emptyList())

@Serializable
internal data class GatewayBackendRefDto(
    val group: String = "",
    val kind: String = "Service",
    val name: String = "",
    /** Left out when the backend is in the route's own namespace. */
    val namespace: String = "",
)
